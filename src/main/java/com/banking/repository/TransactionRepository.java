package com.banking.repository;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.banking.database.ConnectionProvider;
import com.banking.exception.InsufficientBalanceException;
import com.banking.exception.InvalidAccountException;
import com.banking.model.Transaction.TransactionType;
import com.banking.utility.AccountNumberGenerator;

/** Money movement: balance changes recorded in account_transaction, atomically. */
public class TransactionRepository {
    /** MySQL error code ER_CHECK_CONSTRAINT_VIOLATED (a CHECK constraint rejected the statement). */
    private static final int MYSQL_CHECK_CONSTRAINT_VIOLATED = 3819;

    private static final Logger log = LoggerFactory.getLogger(TransactionRepository.class);

    private final ConnectionProvider connections;

    public TransactionRepository(ConnectionProvider connections) {
        this.connections = connections;
    }

    public void deposit(long accountNumber, BigDecimal amount) throws InvalidAccountException {
        requirePositive(amount);

        try {
            applyBalanceChange(accountNumber, amount, TransactionType.DEPOSIT,
                "UPDATE account SET balance = balance + ? WHERE account_number = ?");
        } catch (SQLException e) {
            log.error("Deposit failed for account {}", accountNumber, e);
            throw new IllegalStateException("Deposit failed", e);
        }
    }

    public void withdraw(long accountNumber, BigDecimal amount)
            throws InsufficientBalanceException, InvalidAccountException {
        requirePositive(amount);

        try {
            applyBalanceChange(accountNumber, amount, TransactionType.WITHDRAW,
                "UPDATE account SET balance = balance - ? WHERE account_number = ?");
        } catch (SQLException e) {
            // chk_account_balance (balance >= 0) rejected the update.
            if (e instanceof SQLIntegrityConstraintViolationException
                    && e.getErrorCode() == MYSQL_CHECK_CONSTRAINT_VIOLATED) {
                log.warn("Insufficient funds: withdrawal of {} from account {} rejected", amount, accountNumber);
                throw new InsufficientBalanceException(
                    "Insufficient funds for withdrawal from account %d".formatted(accountNumber));
            }
            log.error("Withdrawal failed for account {}", accountNumber, e);
            throw new IllegalStateException("Withdrawal failed", e);
        }
    }

    public void transfer(long fromAccountNumber, long toAccountNumber, BigDecimal amount)
            throws InsufficientBalanceException, InvalidAccountException {
    }

    /**
     * Changes an account balance and records the matching account_transaction row
     * in one database transaction: either both are committed or neither is.
     */
    private void applyBalanceChange(long accountNumber, BigDecimal amount, TransactionType type, String updateSql)
            throws SQLException, InvalidAccountException {
        try (Connection conn = connections.getConnection()) {
            conn.setAutoCommit(false);
            try {
                AccountRepository.executeForAccount(conn, updateSql, accountNumber, ps -> {
                    ps.setBigDecimal(1, amount);
                    ps.setLong(2, accountNumber);
                });
                AccountRepository.executeForAccount(conn,
                    "INSERT INTO account_transaction (account_id, type, amount, transaction_reference) "
                        + "SELECT account_id, ?, ?, ? FROM account WHERE account_number = ?",
                    accountNumber, ps -> {
                        ps.setString(1, type.name());
                        ps.setBigDecimal(2, amount);
                        ps.setLong(3, AccountNumberGenerator.generate());
                        ps.setLong(4, accountNumber);
                    });
                conn.commit();
                log.info("{} of {} committed on account {}", type, amount, accountNumber);
            } catch (Exception e) {
                log.debug("Rolling back {} on account {}", type, accountNumber);
                try {
                    conn.rollback();
                } catch (SQLException rollbackFailure) {
                    log.error("Rollback failed for {} on account {}", type, accountNumber, rollbackFailure);
                    e.addSuppressed(rollbackFailure);
                }
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    private static void requirePositive(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero");
        }
    }
}
