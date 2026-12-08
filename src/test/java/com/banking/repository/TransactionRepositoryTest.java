package com.banking.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import com.banking.exception.InsufficientBalanceException;
import com.banking.exception.InvalidAccountException;
import com.banking.exception.DataAccessException;
import com.banking.support.JdbcMockTest;

class TransactionRepositoryTest extends JdbcMockTest {

    private static final long FROM = 1_111_111_111L;
    private static final long TO = 2_222_222_222L;
    private static final BigDecimal TEN = new BigDecimal("10.00");

    private static final Instant CREATED = Instant.parse("2026-01-01T00:00:00Z");

    TransactionRepository repo;

    @BeforeEach
    void setUp() {
        repo = new TransactionRepository(connections);
    }

    private static SQLIntegrityConstraintViolationException checkViolation() {
        return new SQLIntegrityConstraintViolationException("chk_account_balance", "HY000", 3819);
    }

    // deposit

    @Test
    void deposit_locksAccountAppliesModelSavesBalanceAndRecordsEntry() throws Exception {
        when(rs.next()).thenReturn(true);
        stubAccountRow("CURRENT", 1L, FROM, 7L, "100.00", CREATED);
        when(ps.executeUpdate()).thenReturn(1);

        repo.deposit(FROM, TEN);

        verify(conn).prepareStatement(contains("FOR UPDATE"));
        verify(conn).prepareStatement("UPDATE account SET balance = ? WHERE account_id = ?");
        verify(ps).setBigDecimal(1, new BigDecimal("110.00"));
        verify(ps).setLong(2, 1L);
        verify(conn).prepareStatement("INSERT INTO account_transaction (account_id, type, amount, transaction_reference) VALUES (?, ?, ?, ?)");
        verify(ps).setLong(1, 1L);
        verify(ps).setString(2, "DEPOSIT");
        verify(ps).setBigDecimal(3, TEN);
        InOrder order = inOrder(conn);
        order.verify(conn).setAutoCommit(false);
        order.verify(conn).commit();
        order.verify(conn).setAutoCommit(true);
        order.verify(conn).close();
        verify(conn, never()).rollback();
    }

    @Test
    void deposit_unknownAccount_rollsBackAndThrowsInvalidAccount() throws Exception {
        when(rs.next()).thenReturn(false);

        assertThrows(InvalidAccountException.class, () -> repo.deposit(FROM, TEN));

        verify(conn, never()).prepareStatement(startsWith("UPDATE"));
        verify(conn, never()).prepareStatement(startsWith("INSERT"));
        verify(conn).rollback();
        verify(conn, never()).commit();
        verify(conn).setAutoCommit(true);
    }

    @Test
    void deposit_sqlErrorWhileSaving_rollsBackAndIsWrappedAsDataAccessException() throws Exception {
        when(rs.next()).thenReturn(true);
        stubAccountRow("CURRENT", 1L, FROM, 7L, "100.00", CREATED);
        SQLException boom = sqlError(1);
        when(ps.executeUpdate()).thenThrow(boom);

        DataAccessException e = assertThrows(DataAccessException.class, () -> repo.deposit(FROM, TEN));

        assertTrue(e.getMessage().startsWith("Deposit failed"));
        assertSame(boom, e.getCause());
        verify(conn).rollback();
        verify(conn).setAutoCommit(true);
    }

    @Test
    void deposit_rollbackAlsoFails_originalErrorKeptRollbackSuppressed() throws Exception {
        when(rs.next()).thenReturn(true);
        stubAccountRow("CURRENT", 1L, FROM, 7L, "100.00", CREATED);
        SQLException original = sqlError(1);
        SQLException rollbackFailure = sqlError(2);
        when(ps.executeUpdate()).thenThrow(original);
        org.mockito.Mockito.doThrow(rollbackFailure).when(conn).rollback();

        DataAccessException e = assertThrows(DataAccessException.class, () -> repo.deposit(FROM, TEN));

        assertSame(original, e.getCause());
        assertTrue(java.util.Arrays.asList(original.getSuppressed()).contains(rollbackFailure));
    }

    @Test
    void deposit_connectionUnavailable_isWrappedAsDataAccessException() {
        SQLException boom = sqlError(1);
        TransactionRepository broken = new TransactionRepository(() -> { throw boom; });

        DataAccessException e = assertThrows(DataAccessException.class, () -> broken.deposit(FROM, TEN));

        assertTrue(e.getMessage().startsWith("Deposit failed"));
        assertSame(boom, e.getCause());
    }

    // withdraw

    @Test
    void withdraw_locksAccountAppliesModelAndRecordsWithdrawEntry() throws Exception {
        when(rs.next()).thenReturn(true);
        stubAccountRow("CURRENT", 1L, FROM, 7L, "100.00", CREATED);
        when(ps.executeUpdate()).thenReturn(1);

        repo.withdraw(FROM, TEN);

        verify(conn).prepareStatement(contains("FOR UPDATE"));
        verify(conn).prepareStatement("UPDATE account SET balance = ? WHERE account_id = ?");
        verify(ps).setBigDecimal(1, new BigDecimal("90.00"));
        verify(ps).setLong(2, 1L);
        verify(conn).prepareStatement("INSERT INTO account_transaction (account_id, type, amount, transaction_reference) VALUES (?, ?, ?, ?)");
        verify(ps).setLong(1, 1L);
        verify(ps).setString(2, "WITHDRAW");
        verify(ps).setBigDecimal(3, TEN);
        verify(conn).commit();
        verify(conn, never()).rollback();
    }

    @Test
    void withdraw_insufficientFunds_rollsBackAndThrowsModelMessage() throws Exception {
        when(rs.next()).thenReturn(true);
        stubAccountRow("CURRENT", 1L, FROM, 7L, "5.00", CREATED);

        InsufficientBalanceException e = assertThrows(InsufficientBalanceException.class,
            () -> repo.withdraw(FROM, TEN));

        assertEquals("Insufficient funds for withdrawal.", e.getMessage());
        verify(conn, never()).prepareStatement(startsWith("UPDATE"));
        verify(conn, never()).prepareStatement(startsWith("INSERT"));
        verify(conn).rollback();
        verify(conn, never()).commit();
    }

    @Test
    void withdraw_savingsBelowMinimum_isRejected() throws Exception {
        when(rs.next()).thenReturn(true);
        stubAccountRow("SAVINGS", 1L, FROM, 7L, "105.00", CREATED);

        InsufficientBalanceException e = assertThrows(InsufficientBalanceException.class,
            () -> repo.withdraw(FROM, TEN));

        assertTrue(e.getMessage().contains("minimum required balance of 100"));
        verify(conn, never()).prepareStatement(startsWith("UPDATE"));
        verify(conn, never()).prepareStatement(startsWith("INSERT"));
        verify(conn).rollback();
        verify(conn, never()).commit();
    }

    @Test
    void withdraw_unknownAccount_throwsInvalidAccount() throws Exception {
        when(rs.next()).thenReturn(false);

        assertThrows(InvalidAccountException.class, () -> repo.withdraw(FROM, TEN));

        verify(conn, never()).prepareStatement(startsWith("UPDATE"));
        verify(conn, never()).prepareStatement(startsWith("INSERT"));
        verify(conn).rollback();
        verify(conn, never()).commit();
    }

    @Test
    void withdraw_sqlError_isWrappedAsDataAccessException() throws Exception {
        when(rs.next()).thenReturn(true);
        stubAccountRow("CURRENT", 1L, FROM, 7L, "100.00", CREATED);
        SQLException boom = sqlError(1);
        when(ps.executeUpdate()).thenThrow(boom);

        DataAccessException e = assertThrows(DataAccessException.class, () -> repo.withdraw(FROM, TEN));

        assertTrue(e.getMessage().startsWith("Withdrawal failed"));
        assertSame(boom, e.getCause());
        verify(conn).rollback();
        verify(conn, never()).commit();
    }

    // transfer  (currently an empty stub in TransactionRepository)

    @Test
    void transfer_success_commitsOnceInsideOneDatabaseTransaction() throws Exception {
        when(ps.executeUpdate()).thenReturn(1);
        when(rs.next()).thenReturn(true);

        repo.transfer(FROM, TO, TEN);

        InOrder order = inOrder(conn);
        order.verify(conn).setAutoCommit(false);
        order.verify(conn).commit();
        order.verify(conn).setAutoCommit(true);
        verify(conn, never()).rollback();
    }

    @Test
    void transfer_debitsSourceAndCreditsDestination() throws Exception {
        when(ps.executeUpdate()).thenReturn(1);

        repo.transfer(FROM, TO, TEN);

        verify(ps).setLong(2, FROM);
        verify(ps).setLong(2, TO);
    }

    @Test
    void transfer_insufficientFunds_rollsBackAndThrows() throws Exception {
        when(ps.executeUpdate()).thenThrow(checkViolation());

        assertThrows(InsufficientBalanceException.class, () -> repo.transfer(FROM, TO, TEN));

        verify(conn).rollback();
        verify(conn, never()).commit();
    }

    @Test
    void transfer_secondUpdateFails_rollsBackFirstUpdate() throws Exception {
        when(ps.executeUpdate()).thenReturn(1).thenThrow(sqlError(1));

        assertThrows(RuntimeException.class, () -> repo.transfer(FROM, TO, TEN));

        verify(conn).rollback();
        verify(conn, never()).commit();
    }

    @Test
    void transfer_unknownAccount_rollsBackAndThrowsInvalidAccount() throws Exception {
        when(ps.executeUpdate()).thenReturn(0);

        assertThrows(InvalidAccountException.class, () -> repo.transfer(FROM, TO, TEN));

        verify(conn, never()).commit();
    }

    @Test
    void transfer_invalidAmountOrSameAccount_rejectedBeforeTouchingDatabase() {
        assertThrows(IllegalArgumentException.class, () -> repo.transfer(FROM, TO, BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class, () -> repo.transfer(FROM, TO, null));
        assertThrows(IllegalArgumentException.class, () -> repo.transfer(FROM, FROM, TEN));

        verifyNoInteractions(conn, ps);
    }
}
