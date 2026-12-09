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
import com.banking.exception.InsufficientBalanceException;
import com.banking.exception.InvalidAccountException;
import com.banking.model.Account;
import com.banking.model.Transaction;
import com.banking.model.Transaction.TransactionType;

/** Money movement: balance changes recorded in account_transaction, atomically. */
public class TransactionRepository {
    private static final Logger log = LoggerFactory.getLogger(TransactionRepository.class);

    private final ConnectionProvider connections;

    public TransactionRepository(ConnectionProvider connections) {
        this.connections = connections;
    }

    public void deposit(long accountNumber, BigDecimal amount) throws InvalidAccountException {
        changeBalance(accountNumber, amount, account -> account.deposit(amount),
            TransactionType.DEPOSIT, "Deposit failed");
    }

    public void withdraw(long accountNumber, BigDecimal amount)
            throws InsufficientBalanceException, InvalidAccountException {
        changeBalance(accountNumber, amount, account -> account.withdraw(amount),
            TransactionType.WITHDRAW, "Withdrawal failed");
    }

    public void transfer(long fromAccountNumber, long toAccountNumber, BigDecimal amount)
            throws InsufficientBalanceException, InvalidAccountException {
        if (fromAccountNumber == toAccountNumber) {
            throw new IllegalArgumentException("Cannot transfer to the same account.");
        }
        try (DbTransaction transaction = DbTransaction.begin(connections)) {
            Connection conn = transaction.connection();
            Account first = AccountRepository.lockByNumber(conn, Math.min(fromAccountNumber, toAccountNumber));
            Account second = AccountRepository.lockByNumber(conn, Math.max(fromAccountNumber, toAccountNumber));
            Account from = fromAccountNumber < toAccountNumber ? first : second;
            Account to = fromAccountNumber < toAccountNumber ? second : first;
            Account updatedFrom = from.withdraw(amount);
            Account updatedTo = to.deposit(amount);
            AccountRepository.saveBalance(conn, updatedFrom);
            AccountRepository.saveBalance(conn, updatedTo);
            long reference = NumberGenerator.generate();
            insertEntry(conn, from.accountId(), TransactionType.TRANSFER_OUT, amount, reference);
            insertEntry(conn, to.accountId(), TransactionType.TRANSFER_IN, amount, reference);
            transaction.commit();
            log.info("Transfer of {} committed from account {} to account {}", amount,
                fromAccountNumber, toAccountNumber);
        } catch (SQLException e) {
            throw Jdbc.translate(e, "Transfer failed");
        }
    }

    /** Returns the account's ledger entries, newest first; empty if it has none. */
    public List<Transaction> findByAccountNumber(long accountNumber) throws InvalidAccountException {
        Account account = new AccountRepository(connections).findByNumber(accountNumber);
        return Jdbc.queryList(connections,
            "SELECT * FROM account_transaction WHERE account_id = ? ORDER BY created_at DESC, transaction_id DESC",
            ps -> ps.setLong(1, account.accountId()), RowMappers.TRANSACTION, "Transaction lookup failed");
    }

    /** Returns every ledger entry in the database, newest first; empty if there are none. */
    public List<Transaction> findAll() {
        return Jdbc.queryList(connections,
            "SELECT * FROM account_transaction ORDER BY created_at DESC, transaction_id DESC",
            RowMappers.TRANSACTION, "Transaction lookup failed");
    }

    @FunctionalInterface
    private interface BalanceChange<E extends Exception> {
        Account apply(Account account) throws E;
    }

    /** Locks, changes and persists an account balance together with its ledger entry. */
    private <E extends Exception> void changeBalance(long accountNumber, BigDecimal amount, BalanceChange<E> change,
            TransactionType type, String failureContext)
            throws E, InvalidAccountException {
        try (DbTransaction transaction = DbTransaction.begin(connections)) {
            Connection conn = transaction.connection();
            Account account = AccountRepository.lockByNumber(conn, accountNumber);
            Account updated = change.apply(account);
            AccountRepository.saveBalance(conn, updated);
            insertEntry(conn, updated.accountId(), type, amount, NumberGenerator.generate());
            transaction.commit();
            log.info("{} of {} committed on account {}", type, amount, accountNumber);
        } catch (SQLException e) {
            throw Jdbc.translate(e, failureContext);
        }
    }

    static void insertEntry(Connection conn, long accountId, TransactionType type,
            BigDecimal amount, long reference) throws SQLException {
        Jdbc.executeUpdate(conn,
            "INSERT INTO account_transaction (account_id, type, amount, transaction_reference) VALUES (?, ?, ?, ?)",
            ps -> {
                ps.setLong(1, accountId);
                ps.setString(2, type.name());
                ps.setBigDecimal(3, amount);
                ps.setLong(4, reference);
            });
    }
}
