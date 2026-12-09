package com.banking.repository;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.banking.database.ConnectionProvider;
import com.banking.database.DbTransaction;
import com.banking.database.Jdbc;
import com.banking.database.RowMappers;
import com.banking.exception.AccountNotEmptyException;
import com.banking.exception.DataAccessException;
import com.banking.exception.InvalidAccountException;
import com.banking.exception.InvalidCustomerException;
import com.banking.model.Account;

/** JDBC access to the account table. */
public class AccountRepository {
    private static final Logger log = LoggerFactory.getLogger(AccountRepository.class);

    static final String ACCOUNT_NOT_FOUND = "Failed to find account for number: %d";

    private static final int MAX_NUMBER_ATTEMPTS = 5;

    private final ConnectionProvider connections;

    public AccountRepository(ConnectionProvider connections) {
        this.connections = connections;
    }

    /** Generates a random account number, retrying in the unlikely event it is already taken. */
    public Account create(long customerId, Account.AccountType accountType, BigDecimal initialDeposit) {
        accountType.requireMinimum(initialDeposit);
        for (int attempt = 0; attempt < MAX_NUMBER_ATTEMPTS; attempt++) {
            long accountNumber = NumberGenerator.generate();
            if (insert(customerId, accountNumber, accountType, initialDeposit)) {
                log.info("Created {} account {} for customer {}", accountType, accountNumber, customerId);
                try {
                    return findByNumber(accountNumber);
                } catch (InvalidAccountException e) {
                    throw new DataAccessException(
                        "Account was created but could not be read back: " + e.getMessage(), e);
                }
            }
        }
        log.error("Could not generate a unique account number after {} attempts", MAX_NUMBER_ATTEMPTS);
        throw new DataAccessException("Could not generate a unique account number");
    }

    /** @return true if inserted, false if the account number was already in use */
    private boolean insert(long customerId, long accountNumber, Account.AccountType accountType,
            BigDecimal initialDeposit) {
        final String sql =
            "INSERT INTO account (account_number, customer_id, account_type, balance) VALUES (?, ?, ?, ?)";

        try {
            return Jdbc.executeUpdate(connections, sql, ps -> {
                ps.setLong(1, accountNumber);
                ps.setLong(2, customerId);
                ps.setString(3, accountType.name());
                ps.setBigDecimal(4, initialDeposit);
            }) >= 1;
        } catch (SQLException e) {
            if (Jdbc.isDuplicateKey(e)) {
                log.debug("Account number {} already in use, retrying", accountNumber);
                return false;
            }
            if (Jdbc.isForeignKeyViolation(e)) {
                log.warn("Create account rejected: no customer with id {}", customerId);
                throw InvalidCustomerException.noSuchCustomer(customerId, e);
            }
            throw Jdbc.translate(e, "Create account failed");
        }
    }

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

    public Account updateBalance(long accountNumber, BigDecimal newBalance) throws InvalidAccountException {
        try (DbTransaction tx = DbTransaction.begin(connections)) {
            Account account = lockByNumber(tx.connection(), accountNumber).overrideBalance(newBalance);
            saveBalance(tx.connection(), account);
            tx.commit();
            return account;
        } catch (SQLException e) {
            throw Jdbc.translate(e, "Update account failed");
        }
    }

    public Account findByNumber(long accountNumber) throws InvalidAccountException {
        final String sql = "SELECT * FROM account WHERE account_number = ?";

        Account account = Jdbc.queryOne(connections, sql, ps -> ps.setLong(1, accountNumber),
            RowMappers.ACCOUNT, "Account lookup failed");
        if (account != null) {
            return account;
        }

        throw new InvalidAccountException(ACCOUNT_NOT_FOUND.formatted(accountNumber));
    }

    public List<Account> findAll() {
        final String sql = "SELECT * FROM account ORDER BY account_number";

        return Jdbc.queryList(connections, sql, RowMappers.ACCOUNT, "findAll Accounts lookup failed.");
    }

    public BigDecimal getBalance(long accountNumber) throws InvalidAccountException {
        return findByNumber(accountNumber).balance();
    }

    /** Locks an account row without closing the caller-owned connection. */
    static Account lockByNumber(Connection conn, long accountNumber)
            throws SQLException, InvalidAccountException {
        final String sql = "SELECT * FROM account WHERE account_number = ? FOR UPDATE";
        Account account = Jdbc.queryOne(conn, sql, ps -> ps.setLong(1, accountNumber), RowMappers.ACCOUNT);
        if (account == null) {
            throw new InvalidAccountException(ACCOUNT_NOT_FOUND.formatted(accountNumber));
        }
        return account;
    }

    /** Persists a balance without closing the caller-owned connection. */
    static void saveBalance(Connection conn, Account account) throws SQLException {
        Jdbc.executeUpdate(conn, "UPDATE account SET balance = ? WHERE account_id = ?", ps -> {
            ps.setBigDecimal(1, account.balance());
            ps.setLong(2, account.accountId());
        });
    }

}
