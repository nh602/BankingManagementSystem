package com.banking.repository;

import com.banking.database.connection.ConnectionProvider;
import com.banking.database.connection.DbTransaction;
import com.banking.database.jdbc.Jdbc;
import com.banking.database.jdbc.RowMappers;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.banking.exception.AccountNotEmptyException;
import com.banking.exception.DataAccessException;
import com.banking.exception.InvalidAccountException;
import com.banking.exception.InvalidCustomerException;
import com.banking.model.Account;
import com.banking.model.Transaction.TransactionType;

/**
 * JDBC access to the {@code account} table.
 *
 * <p>Reads go through {@link Jdbc}; anything that changes a balance runs inside a
 * {@link DbTransaction} on a row locked with {@code SELECT ... FOR UPDATE}, so two concurrent
 * operations on the same account cannot overwrite each other. Package-private helpers
 * ({@code lockByNumber}, {@code saveBalance}) let {@link TransactionRepository} join its own transaction.
 */
public class AccountRepository {
    private static final Logger log = LoggerFactory.getLogger(AccountRepository.class);

    static final String ACCOUNT_NOT_FOUND = "Failed to find account for number: %d";

    private static final int MAX_NUMBER_ATTEMPTS = 5;

    private final ConnectionProvider connections;

    public AccountRepository(ConnectionProvider connections) {
        this.connections = connections;
    }

    /**
     * Opens an account with a random account number, retrying (up to 5 times) in the unlikely
     * event the number is already taken. The insert, and the {@code OPENING_DEPOSIT} ledger entry
     * when the deposit is non-zero, commit together.
     *
     * @return the new account, read back from the database
     * @throws IllegalArgumentException if the deposit is below the account type's minimum
     * @throws InvalidCustomerException if the customer does not exist
     * @throws DataAccessException if no unique number could be found or the database fails
     */
    public Account create(long customerId, Account.AccountType accountType, BigDecimal initialDeposit) {
        accountType.requireMinimum(initialDeposit);
        for (int attempt = 0; attempt < MAX_NUMBER_ATTEMPTS; attempt++) {
            long accountNumber = NumberGenerator.generate();
            try (DbTransaction tx = DbTransaction.begin(connections)) {
                if (!insert(tx.connection(), customerId, accountNumber, accountType, initialDeposit)) {
                    continue;
                }
                Account account;
                try {
                    account = lockByNumber(tx.connection(), accountNumber);
                } catch (InvalidAccountException e) {
                    throw new DataAccessException(
                        "Account was created but could not be read back: " + e.getMessage(), e);
                }
                if (initialDeposit.signum() != 0) {
                    TransactionRepository.insertEntry(tx.connection(), account.accountId(),
                        TransactionType.OPENING_DEPOSIT,
                        initialDeposit, NumberGenerator.generate());
                }
                tx.commit();
                log.info("Created {} account {} for customer {}", accountType, accountNumber, customerId);
                return account;
            } catch (SQLException e) {
                if (Jdbc.isDuplicateKey(e)) {
                    log.debug("Account number {} already in use, retrying", accountNumber);
                    continue;
                }
                if (Jdbc.isForeignKeyViolation(e)) {
                    log.warn("Create account rejected: no customer with id {}", customerId);
                    throw InvalidCustomerException.noSuchCustomer(customerId, e);
                }
                throw Jdbc.translate(e, "Create account failed");
            }
        }
        log.error("Could not generate a unique account number after {} attempts", MAX_NUMBER_ATTEMPTS);
        throw new DataAccessException("Could not generate a unique account number");
    }

    /** Inserts using the caller-owned connection; duplicate numbers propagate to the retry loop. */
    private boolean insert(Connection conn, long customerId, long accountNumber, Account.AccountType accountType,
            BigDecimal initialDeposit) throws SQLException {
        final String sql =
            "INSERT INTO account (account_number, customer_id, account_type, balance) VALUES (?, ?, ?, ?)";

        return Jdbc.executeUpdate(conn, sql, ps -> {
            ps.setLong(1, accountNumber);
            ps.setLong(2, customerId);
            ps.setString(3, accountType.name());
            ps.setBigDecimal(4, initialDeposit);
        }) >= 1;
    }

    /**
     * Deletes an account, but only an empty one.
     *
     * @throws InvalidAccountException if no such account exists
     * @throws AccountNotEmptyException if the balance is above zero, or the account has ledger
     *         entries (the database refuses to orphan them)
     */
    public void delete(long accountNumber) throws InvalidAccountException {
        try (DbTransaction tx = DbTransaction.begin(connections)) {
            Account account = lockByNumber(tx.connection(), accountNumber);
            if (account.balance().signum() > 0) {
                throw new AccountNotEmptyException(
                    "Account %d still has a balance of %s; withdraw or transfer it first."
                        .formatted(accountNumber, account.balance()));
            }

            Jdbc.executeUpdate(tx.connection(), "DELETE FROM account WHERE account_number = ?",
                ps -> ps.setLong(1, accountNumber));
            tx.commit();
        } catch (SQLException e) {
            if (Jdbc.isReferencedRowViolation(e)) {
                AccountNotEmptyException failure = new AccountNotEmptyException(
                    "Account %d has transaction history and cannot be deleted.".formatted(accountNumber));
                failure.initCause(e);
                throw failure;
            }
            throw Jdbc.translate(e, "Delete account failed");
        }
    }

    /**
     * Overrides an account's balance and records the difference as an {@code ADJUSTMENT_UP} or
     * {@code ADJUSTMENT_DOWN} ledger entry (none if the balance is unchanged), atomically.
     *
     * @return the account with the new balance
     * @throws InvalidAccountException if no such account exists
     * @throws IllegalArgumentException if the new balance is below the account type's minimum
     */
    public Account updateBalance(long accountNumber, BigDecimal newBalance) throws InvalidAccountException {
        try (DbTransaction tx = DbTransaction.begin(connections)) {
            Account account = lockByNumber(tx.connection(), accountNumber);
            BigDecimal oldBalance = account.balance();
            account = account.overrideBalance(newBalance);
            saveBalance(tx.connection(), account);
            BigDecimal delta = newBalance.subtract(oldBalance);
            if (delta.signum() != 0) {
                TransactionRepository.insertEntry(tx.connection(), account.accountId(),
                    delta.signum() > 0 ? TransactionType.ADJUSTMENT_UP
                        : TransactionType.ADJUSTMENT_DOWN,
                    delta.abs(), NumberGenerator.generate());
            }
            tx.commit();
            return account;
        } catch (SQLException e) {
            throw Jdbc.translate(e, "Update account failed");
        }
    }

    /**
     * Reads an account without locking it.
     *
     * @throws InvalidAccountException if no such account exists
     */
    public Account findByNumber(long accountNumber) throws InvalidAccountException {
        final String sql = "SELECT * FROM account WHERE account_number = ?";

        Account account = Jdbc.queryOne(connections, sql, ps -> ps.setLong(1, accountNumber),
            RowMappers.ACCOUNT, "Account lookup failed");
        if (account != null) {
            return account;
        }

        throw new InvalidAccountException(ACCOUNT_NOT_FOUND.formatted(accountNumber));
    }

    /** @return every account ordered by account number; empty if there are none */
    public List<Account> findAll() {
        final String sql = "SELECT * FROM account ORDER BY account_number";

        return Jdbc.queryList(connections, sql, RowMappers.ACCOUNT, "findAll Accounts lookup failed.");
    }

    /**
     * @return the account's current balance
     * @throws InvalidAccountException if no such account exists
     */
    public BigDecimal getBalance(long accountNumber) throws InvalidAccountException {
        return findByNumber(accountNumber).balance();
    }

    /**
     * Reads an account with {@code FOR UPDATE}, so other transactions block on that row until the
     * caller's transaction ends. Must be called on a connection inside a {@link DbTransaction};
     * the connection is left open.
     *
     * @throws InvalidAccountException if no such account exists
     */
    static Account lockByNumber(Connection conn, long accountNumber)
            throws SQLException, InvalidAccountException {
        final String sql = "SELECT * FROM account WHERE account_number = ? FOR UPDATE";
        Account account = Jdbc.queryOne(conn, sql, ps -> ps.setLong(1, accountNumber), RowMappers.ACCOUNT);
        if (account == null) {
            throw new InvalidAccountException(ACCOUNT_NOT_FOUND.formatted(accountNumber));
        }
        return account;
    }

    /**
     * Writes the account's balance to its row. Does not record a ledger entry; the caller must
     * (see {@link TransactionRepository#insertEntry}). Leaves the connection open.
     */
    static void saveBalance(Connection conn, Account account) throws SQLException {
        Jdbc.executeUpdate(conn, "UPDATE account SET balance = ? WHERE account_id = ?", ps -> {
            ps.setBigDecimal(1, account.balance());
            ps.setLong(2, account.accountId());
        });
    }

}
