package com.banking.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;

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
    void deposit_updatesBalanceRecordsTransactionAndCommitsAtomically() throws Exception {
        when(ps.executeUpdate()).thenReturn(1);

        repo.deposit(FROM, TEN);

        verify(conn).prepareStatement("UPDATE account SET balance = balance + ? WHERE account_number = ?");
        verify(conn).prepareStatement(org.mockito.ArgumentMatchers.contains("INSERT INTO account_transaction"));
        verify(ps).setString(1, "DEPOSIT");
        InOrder order = inOrder(conn);
        order.verify(conn).setAutoCommit(false);
        order.verify(conn).commit();
        order.verify(conn).setAutoCommit(true);
        verify(conn, never()).rollback();
        verify(conn).close();
    }

    @Test
    void deposit_unknownAccount_rollsBackAndThrowsInvalidAccount() throws Exception {
        when(ps.executeUpdate()).thenReturn(0);

        assertThrows(InvalidAccountException.class, () -> repo.deposit(FROM, TEN));

        verify(conn).rollback();
        verify(conn, never()).commit();
        verify(conn).setAutoCommit(true);
    }

    @Test
    void deposit_transactionRowNotInserted_rollsBackBalanceChange() throws Exception {
        when(ps.executeUpdate()).thenReturn(1, 0);

        assertThrows(InvalidAccountException.class, () -> repo.deposit(FROM, TEN));

        verify(conn).rollback();
        verify(conn, never()).commit();
    }

    @Test
    void deposit_nonPositiveOrNullAmount_rejectedBeforeTouchingDatabase() {
        assertThrows(IllegalArgumentException.class, () -> repo.deposit(FROM, BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class, () -> repo.deposit(FROM, new BigDecimal("-1")));
        assertThrows(IllegalArgumentException.class, () -> repo.deposit(FROM, null));

        verifyNoInteractions(conn, ps);
    }

    @Test
    void deposit_sqlError_rollsBackAndIsWrapped() throws Exception {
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
        SQLException original = sqlError(1);
        SQLException rollbackFailure = sqlError(2);
        when(ps.executeUpdate()).thenThrow(original);
        org.mockito.Mockito.doThrow(rollbackFailure).when(conn).rollback();

        DataAccessException e = assertThrows(DataAccessException.class, () -> repo.deposit(FROM, TEN));

        assertSame(original, e.getCause());
        assertTrue(java.util.Arrays.asList(original.getSuppressed()).contains(rollbackFailure));
    }

    @Test
    void deposit_connectionUnavailable_isWrapped() {
        TransactionRepository broken = new TransactionRepository(() -> { throw sqlError(1); });

        assertThrows(DataAccessException.class, () -> broken.deposit(FROM, TEN));
    }

    // withdraw

    @Test
    void withdraw_commitsBalanceDecreaseAndWithdrawTransaction() throws Exception {
        when(ps.executeUpdate()).thenReturn(1);

        repo.withdraw(FROM, TEN);

        verify(conn).prepareStatement("UPDATE account SET balance = balance - ? WHERE account_number = ?");
        verify(ps).setString(1, "WITHDRAW");
        verify(conn).commit();
    }

    @Test
    void withdraw_insufficientFunds_checkConstraint_throwsInsufficientBalanceAndRollsBack() throws Exception {
        when(ps.executeUpdate()).thenThrow(checkViolation());

        InsufficientBalanceException e = assertThrows(InsufficientBalanceException.class,
            () -> repo.withdraw(FROM, TEN));

        assertEquals("Insufficient funds for withdrawal from account " + FROM, e.getMessage());
        verify(conn).rollback();
        verify(conn, never()).commit();
    }

    @Test
    void withdraw_otherIntegrityViolation_isNotTreatedAsInsufficientFunds() throws Exception {
        when(ps.executeUpdate()).thenThrow(new SQLIntegrityConstraintViolationException("fk", "23000", 1452));

        assertThrows(DataAccessException.class, () -> repo.withdraw(FROM, TEN));
    }

    @Test
    void withdraw_unknownAccount_throwsInvalidAccount() throws Exception {
        when(ps.executeUpdate()).thenReturn(0);

        assertThrows(InvalidAccountException.class, () -> repo.withdraw(FROM, TEN));
        verify(conn).rollback();
    }

    @Test
    void withdraw_nonPositiveAmount_rejectedBeforeTouchingDatabase() {
        assertThrows(IllegalArgumentException.class, () -> repo.withdraw(FROM, BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class, () -> repo.withdraw(FROM, null));

        verifyNoInteractions(conn, ps);
    }

    @Test
    void withdraw_sqlError_isWrapped() throws Exception {
        when(ps.executeUpdate()).thenThrow(sqlError(1));

        DataAccessException e = assertThrows(DataAccessException.class, () -> repo.withdraw(FROM, TEN));

        assertTrue(e.getMessage().startsWith("Withdrawal failed"));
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
