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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.util.List;
import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.mockito.ArgumentCaptor;

import com.banking.exception.InsufficientBalanceException;
import com.banking.exception.InvalidAccountException;
import com.banking.exception.DataAccessException;
import com.banking.model.Transaction;
import com.banking.model.Transaction.TransactionType;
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

    // transfer

    @Test
    void transfer_sameAccount_isRejectedBeforeAnyDatabaseWork() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
            () -> repo.transfer(FROM, FROM, TEN));

        assertEquals("Cannot transfer to the same account.", e.getMessage());
        verifyNoInteractions(conn, ps, rs);
    }

    @Test
    void transfer_success_movesMoneyWritesBothLedgerRowsAndCommitsOnce() throws Exception {
        stubTransferAccounts("CURRENT", "100.00");
        when(ps.executeUpdate()).thenReturn(1);

        repo.transfer(FROM, TO, TEN);

        InOrder writes = inOrder(ps);
        writes.verify(ps).setBigDecimal(1, new BigDecimal("90.00"));
        writes.verify(ps).setLong(2, 1L);
        writes.verify(ps).executeUpdate();
        writes.verify(ps).setBigDecimal(1, new BigDecimal("210.00"));
        writes.verify(ps).setLong(2, 2L);
        writes.verify(ps).executeUpdate();
        writes.verify(ps).setLong(1, 1L);
        writes.verify(ps).setString(2, "TRANSFER_OUT");
        writes.verify(ps).setBigDecimal(3, TEN);
        writes.verify(ps).executeUpdate();
        writes.verify(ps).setLong(1, 2L);
        writes.verify(ps).setString(2, "TRANSFER_IN");
        writes.verify(ps).setBigDecimal(3, TEN);
        writes.verify(ps).executeUpdate();
        ArgumentCaptor<Long> references = ArgumentCaptor.forClass(Long.class);
        verify(ps, times(2)).setLong(org.mockito.ArgumentMatchers.eq(4), references.capture());
        assertEquals(references.getAllValues().get(0), references.getAllValues().get(1));
        InOrder transaction = inOrder(conn);
        transaction.verify(conn).setAutoCommit(false);
        transaction.verify(conn).commit();
        transaction.verify(conn).setAutoCommit(true);
        verify(conn, times(1)).commit();
        verify(conn, never()).rollback();
    }

    @Test
    void transfer_locksLowerAccountNumberFirst_evenWhenSourceHasHigherNumber() throws Exception {
        stubTransferAccounts("CURRENT", "100.00");
        when(ps.executeUpdate()).thenReturn(1);

        repo.transfer(TO, FROM, TEN);

        InOrder locks = inOrder(conn, ps);
        locks.verify(conn).prepareStatement(contains("FOR UPDATE"));
        locks.verify(ps).setLong(1, FROM);
        locks.verify(ps).executeQuery();
        locks.verify(conn).prepareStatement(contains("FOR UPDATE"));
        locks.verify(ps).setLong(1, TO);
        locks.verify(ps).executeQuery();
        InOrder balances = inOrder(ps);
        balances.verify(ps).setBigDecimal(1, new BigDecimal("190.00"));
        balances.verify(ps).setLong(2, 2L);
        balances.verify(ps).setBigDecimal(1, new BigDecimal("110.00"));
        balances.verify(ps).setLong(2, 1L);
        verify(conn).commit();
    }

    @Test
    void transfer_insufficientFunds_rollsBackAndWritesNothing() throws Exception {
        stubTransferAccounts("CURRENT", "5.00");

        InsufficientBalanceException e = assertThrows(InsufficientBalanceException.class,
            () -> repo.transfer(FROM, TO, TEN));

        assertEquals("Insufficient funds for withdrawal.", e.getMessage());
        verify(conn).rollback();
        verify(conn, never()).prepareStatement(startsWith("UPDATE"));
        verify(conn, never()).prepareStatement(startsWith("INSERT"));
        verify(conn, never()).commit();
    }

    @Test
    void transfer_savingsSourceBelowMinimum_isRejected() throws Exception {
        stubTransferAccounts("SAVINGS", "105.00");

        InsufficientBalanceException e = assertThrows(InsufficientBalanceException.class,
            () -> repo.transfer(FROM, TO, TEN));

        assertTrue(e.getMessage().contains("minimum required balance of 100"));
        verify(conn).rollback();
        verify(conn, never()).prepareStatement(startsWith("UPDATE"));
        verify(conn, never()).prepareStatement(startsWith("INSERT"));
        verify(conn, never()).commit();
    }

    @Test
    void transfer_unknownDestination_rollsBackAndThrowsInvalidAccount() throws Exception {
        ResultSet rsFrom = mock(ResultSet.class);
        ResultSet rsTo = mock(ResultSet.class);
        stubAccountRow(rsFrom, "CURRENT", 1L, FROM, 7L, "100.00", CREATED);
        when(rsFrom.next()).thenReturn(true);
        when(rsTo.next()).thenReturn(false);
        when(ps.executeQuery()).thenReturn(rsFrom, rsTo);

        InvalidAccountException e = assertThrows(InvalidAccountException.class,
            () -> repo.transfer(FROM, TO, TEN));

        assertEquals("Failed to find account for number: " + TO, e.getMessage());
        verify(conn).rollback();
        verify(conn, never()).prepareStatement(startsWith("UPDATE"));
        verify(conn, never()).prepareStatement(startsWith("INSERT"));
        verify(conn, never()).commit();
    }

    @Test
    void transfer_unknownSource_throwsInvalidAccount() throws Exception {
        when(rs.next()).thenReturn(false);

        InvalidAccountException e = assertThrows(InvalidAccountException.class,
            () -> repo.transfer(FROM, TO, TEN));

        assertEquals("Failed to find account for number: " + FROM, e.getMessage());
        verify(conn).rollback();
        verify(conn, never()).prepareStatement(startsWith("UPDATE"));
        verify(conn, never()).prepareStatement(startsWith("INSERT"));
        verify(conn, never()).commit();
    }

    @Test
    void transfer_laterStatementFails_rollsBackAndWrapsAsDataAccessException() throws Exception {
        stubTransferAccounts("CURRENT", "100.00");
        SQLException boom = sqlError(1);
        when(ps.executeUpdate()).thenReturn(1).thenThrow(boom);

        DataAccessException e = assertThrows(DataAccessException.class,
            () -> repo.transfer(FROM, TO, TEN));

        assertTrue(e.getMessage().startsWith("Transfer failed"));
        assertSame(boom, e.getCause());
        verify(conn).rollback();
        verify(conn, never()).commit();
    }

    private void stubTransferAccounts(String fromType, String fromBalance) throws SQLException {
        ResultSet rsFrom = mock(ResultSet.class);
        ResultSet rsTo = mock(ResultSet.class);
        stubAccountRow(rsFrom, fromType, 1L, FROM, 7L, fromBalance, CREATED);
        stubAccountRow(rsTo, "SAVINGS", 2L, TO, 8L, "200.00", CREATED);
        when(rsFrom.next()).thenReturn(true);
        when(rsTo.next()).thenReturn(true);
        when(ps.executeQuery()).thenReturn(rsFrom, rsTo);
    }

    // findByAccountNumber

    private void stubTransactionRow(long id, String type, String amount, long reference) throws SQLException {
        when(rs.getLong("transaction_id")).thenReturn(id);
        when(rs.getLong("account_id")).thenReturn(1L);
        when(rs.getString("type")).thenReturn(type);
        when(rs.getBigDecimal("amount")).thenReturn(new BigDecimal(amount));
        when(rs.getLong("transaction_reference")).thenReturn(reference);
        when(rs.getTimestamp("created_at")).thenReturn(Timestamp.from(CREATED));
    }

    @Test
    void findByAccountNumber_returnsEntriesForAccountNewestFirst() throws Exception {
        // one account lookup row, then two ledger rows, then end of results
        when(rs.next()).thenReturn(true, true, true, false);
        stubAccountRow("CURRENT", 1L, FROM, 7L, "100.00", CREATED);
        stubTransactionRow(5L, "DEPOSIT", "10.00", 99L);

        List<Transaction> result = repo.findByAccountNumber(FROM);

        verify(conn).prepareStatement(contains("ORDER BY created_at DESC, transaction_id DESC"));
        verify(ps).setLong(1, 1L);
        assertEquals(2, result.size());
        assertEquals(new Transaction(5L, 1L, TransactionType.DEPOSIT, new BigDecimal("10.00"), 99L, CREATED),
            result.get(0));
    }

    @Test
    void findByAccountNumber_noEntries_returnsEmptyList() throws Exception {
        when(rs.next()).thenReturn(true, false);
        stubAccountRow("CURRENT", 1L, FROM, 7L, "100.00", CREATED);

        assertTrue(repo.findByAccountNumber(FROM).isEmpty());
    }

    @Test
    void findByAccountNumber_unknownAccount_throwsWithoutQueryingTransactions() throws Exception {
        when(rs.next()).thenReturn(false);

        assertThrows(InvalidAccountException.class, () -> repo.findByAccountNumber(FROM));

        verify(conn, never()).prepareStatement(contains("account_transaction"));
    }

    // findAll

    @Test
    void findAll_returnsEveryEntryNewestFirst() throws Exception {
        when(rs.next()).thenReturn(true, true, false);
        stubTransactionRow(5L, "DEPOSIT", "10.00", 99L);

        List<Transaction> result = repo.findAll();

        verify(conn).prepareStatement(
            "SELECT * FROM account_transaction ORDER BY created_at DESC, transaction_id DESC");
        assertEquals(2, result.size());
        assertEquals(new Transaction(5L, 1L, TransactionType.DEPOSIT, new BigDecimal("10.00"), 99L, CREATED),
            result.get(0));
    }

    @Test
    void findAll_noEntries_returnsEmptyList() throws Exception {
        when(rs.next()).thenReturn(false);

        assertTrue(repo.findAll().isEmpty());
    }
}
