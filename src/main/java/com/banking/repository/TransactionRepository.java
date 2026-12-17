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

import com.banking.exception.InsufficientBalanceException;
import com.banking.exception.InvalidAccountException;
import com.banking.model.Account;
import com.banking.model.Transaction;
import com.banking.model.Transaction.TransactionType;

/**
 * Money movement. Every balance change is written together with a matching row in the
 * {@code account_transaction} ledger inside one {@link DbTransaction}, so the two can never
 * disagree: either both are saved or neither is.
 *
 * <p>Business rules (positive amounts, minimum balance) are applied by the {@link Account} object
 * before anything is saved; this class only locks rows, persists the result and records the entry.
 */
public class TransactionRepository {
    private static final Logger log = LoggerFactory.getLogger(TransactionRepository.class);

    private final ConnectionProvider connections;

    public TransactionRepository(ConnectionProvider connections) {
        this.connections = connections;
    }

    /**
     * Adds money to an account and records a {@code DEPOSIT} entry.
     *
     * @throws InvalidAccountException if no such account exists
     * @throws IllegalArgumentException if the amount is not positive
     */
    public void deposit(long accountNumber, BigDecimal amount) throws InvalidAccountException {
        changeBalance(accountNumber, amount, account -> account.deposit(amount),
            TransactionType.DEPOSIT, "Deposit failed");
    }

    /**
     * Removes money from an account and records a {@code WITHDRAW} entry.
     *
     * @throws InvalidAccountException if no such account exists
     * @throws InsufficientBalanceException if the balance would fall below the account type's minimum
     * @throws IllegalArgumentException if the amount is not positive
     */
    public void withdraw(long accountNumber, BigDecimal amount)
            throws InsufficientBalanceException, InvalidAccountException {
        changeBalance(accountNumber, amount, account -> account.withdraw(amount),
            TransactionType.WITHDRAW, "Withdrawal failed");
    }

    /**
     * Moves money between two accounts in one transaction: both balances change and two ledger
     * entries ({@code TRANSFER_OUT} and {@code TRANSFER_IN}) share one transaction reference.
     *
     * <p>Both rows are locked in ascending account-number order regardless of transfer direction,
     * so two opposite transfers (A to B and B to A) cannot deadlock waiting for each other.
     *
     * @throws InvalidAccountException if either account does not exist
     * @throws InsufficientBalanceException if the source cannot afford the amount
     * @throws IllegalArgumentException if the amount is not positive or both accounts are the same
     */
    public void transfer(long fromAccountNumber, long toAccountNumber, BigDecimal amount)
            throws InsufficientBalanceException, InvalidAccountException {
        if (fromAccountNumber == toAccountNumber) {
            throw new IllegalArgumentException("Cannot transfer to the same account.");
        }
        try (DbTransaction transaction = DbTransaction.begin(connections)) {
            // Acquire connection from DbTransaction Helper
            Connection conn = transaction.connection();

            // Lock accounts in order of lowest account ID to prevent deadlock
            Account first = AccountRepository.lockByNumber(conn, Math.min(fromAccountNumber, toAccountNumber));
            Account second = AccountRepository.lockByNumber(conn, Math.max(fromAccountNumber, toAccountNumber));

            // Decipher which account object is in first / second obj
            Account from = fromAccountNumber < toAccountNumber ? first : second;
            Account to = fromAccountNumber < toAccountNumber ? second : first;

            // Create updated account objects (immutable - new objects returned)
            Account updatedFrom = from.withdraw(amount);
            Account updatedTo = to.deposit(amount);

            // Save the new account balances in ledger (database)
            AccountRepository.saveBalance(conn, updatedFrom);
            AccountRepository.saveBalance(conn, updatedTo);

            // Create the transaction
            long reference = NumberGenerator.generate();
            insertEntry(conn, from.accountId(), TransactionType.TRANSFER_OUT, amount, reference);
            insertEntry(conn, to.accountId(), TransactionType.TRANSFER_IN, amount, reference);
            
            // Commit the transaction, releasing row locks.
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

    /**
     * Appends one row to the ledger on the caller's connection, so it commits or rolls back with
     * the caller's transaction.
     *
     * @param reference a number identifying the operation; the two sides of a transfer share one
     */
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
