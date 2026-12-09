package com.banking.repository;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.banking.exception.AccountNotEmptyException;
import com.banking.exception.InvalidAccountException;
import com.banking.exception.InvalidCustomerException;
import com.banking.model.Account;
import com.banking.model.Account.AccountType;
import com.banking.model.SavingsAccount;
import com.banking.exception.DataAccessException;
import com.banking.support.JdbcMockTest;

class AccountRepositoryTest extends JdbcMockTest {

    private static final Instant CREATED = Instant.parse("2026-01-01T00:00:00Z");

    AccountRepository repo;

    @BeforeEach
    void setUp() {
        repo = new AccountRepository(connections);
    }

    // create

    @Test
    void create_savingsWithZero_throwsBeforeTouchingDatabase() throws Exception {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
            () -> repo.create(7L, AccountType.SAVINGS, BigDecimal.ZERO));

        assertEquals("Balance must be at least 100 for a SAVINGS account.", e.getMessage());
        verify(conn, never()).prepareStatement(anyString());
        org.mockito.Mockito.verifyNoInteractions(conn);
    }

    @Test
    void create_savingsBelowMinimum_throwsBeforeTouchingDatabase() throws Exception {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
            () -> repo.create(7L, AccountType.SAVINGS, new BigDecimal("99.99")));

        assertEquals("Balance must be at least 100 for a SAVINGS account.", e.getMessage());
        verify(conn, never()).prepareStatement(anyString());
        org.mockito.Mockito.verifyNoInteractions(conn);
    }

    @Test
    void create_savingsAtMinimum_succeeds() throws Exception {
        when(ps.executeUpdate()).thenReturn(1);
        when(rs.next()).thenReturn(true);
        stubAccountRow("SAVINGS", 1L, 1_234_567_890L, 7L, "100", CREATED);

        Account created = repo.create(7L, AccountType.SAVINGS, new BigDecimal("100"));

        assertInstanceOf(SavingsAccount.class, created);
        assertEquals(new BigDecimal("100"), created.balance());
        verify(ps).setString(3, "SAVINGS");
        verify(ps).setBigDecimal(4, new BigDecimal("100"));
        verify(ps, times(2)).executeUpdate();
        verify(conn).commit();
        verify(conn, never()).rollback();
    }

    @Test
    void create_currentWithZero_succeeds() throws Exception {
        when(ps.executeUpdate()).thenReturn(1);
        when(rs.next()).thenReturn(true);
        stubAccountRow("CURRENT", 1L, 1_234_567_890L, 7L, "0", CREATED);

        Account created = repo.create(7L, AccountType.CURRENT, BigDecimal.ZERO);

        assertEquals(AccountType.CURRENT, created.accountType());
        assertEquals(BigDecimal.ZERO, created.balance());
        verify(ps).setString(3, "CURRENT");
        verify(ps).setBigDecimal(4, BigDecimal.ZERO);
        verify(ps).executeUpdate();
        verify(conn, never()).prepareStatement(contains("INSERT INTO account_transaction"));
        verify(conn).commit();
        verify(conn, never()).rollback();
    }

    @Test
    void create_insertsRowWithGeneratedNumberAndReturnsStoredAccount() throws Exception {
        when(ps.executeUpdate()).thenReturn(1);
        when(rs.next()).thenReturn(true);
        stubAccountRow("SAVINGS", 1L, 1_234_567_890L, 7L, "150.00", CREATED);

        Account created = repo.create(7L, AccountType.SAVINGS, new BigDecimal("150.00"));

        assertInstanceOf(SavingsAccount.class, created);
        ArgumentCaptor<Long> number = ArgumentCaptor.forClass(Long.class);
        // The account insert and read-back use the same number; the ledger uses the account id.
        verify(ps, times(3)).setLong(org.mockito.ArgumentMatchers.eq(1), number.capture());
        assertEquals(number.getAllValues().get(0), number.getAllValues().get(1));
        assertEquals(1L, number.getAllValues().get(2));
        assertEquals(10, String.valueOf(number.getAllValues().get(0)).length(), "account number should be 10 digits");
        verify(ps).setLong(2, 7L);
        verify(ps).setString(3, "SAVINGS");
        verify(ps).setBigDecimal(4, new BigDecimal("150.00"));
        verify(conn).prepareStatement("SELECT * FROM account WHERE account_number = ? FOR UPDATE");
        verify(conn).prepareStatement(
            "INSERT INTO account_transaction (account_id, type, amount, transaction_reference) VALUES (?, ?, ?, ?)");
        verify(ps).setString(2, "OPENING_DEPOSIT");
        verify(ps).setBigDecimal(3, new BigDecimal("150.00"));
        ArgumentCaptor<Long> reference = ArgumentCaptor.forClass(Long.class);
        verify(ps).setLong(org.mockito.ArgumentMatchers.eq(4), reference.capture());
        assertEquals(10, String.valueOf(reference.getValue()).length(), "reference should be 10 digits");
        org.mockito.InOrder order = org.mockito.Mockito.inOrder(conn, ps);
        order.verify(conn).setAutoCommit(false);
        order.verify(ps).executeUpdate();
        order.verify(ps).executeQuery();
        order.verify(ps).executeUpdate();
        order.verify(conn).commit();
        verify(conn, never()).rollback();
        verify(conn).close();
    }

    @Test
    void create_duplicateAccountNumber_retriesWithNewNumber() throws Exception {
        when(ps.executeUpdate()).thenThrow(sqlError(MYSQL_DUPLICATE_KEY)).thenReturn(1);
        when(rs.next()).thenReturn(true);
        stubAccountRow("CURRENT", 1L, 1_234_567_890L, 7L, "0", CREATED);

        Account created = repo.create(7L, AccountType.CURRENT, BigDecimal.ZERO);

        assertEquals(1L, created.accountId());
        verify(ps, times(2)).executeUpdate();
        org.mockito.InOrder order = org.mockito.Mockito.inOrder(conn, ps);
        order.verify(ps).executeUpdate();
        order.verify(conn).rollback();
        order.verify(ps).executeUpdate();
        order.verify(conn).commit();
        verify(conn).rollback();
        verify(conn).commit();
        verify(conn, times(2)).close();
    }

    @Test
    void create_numberAlwaysTaken_givesUpAfterFiveAttempts() throws Exception {
        when(ps.executeUpdate()).thenThrow(sqlError(MYSQL_DUPLICATE_KEY));

        DataAccessException e = assertThrows(DataAccessException.class,
            () -> repo.create(7L, AccountType.SAVINGS, new BigDecimal("150.00")));

        assertEquals("Could not generate a unique account number", e.getMessage());
        verify(ps, times(5)).executeUpdate();
        verify(conn, times(5)).rollback();
        verify(conn, never()).commit();
    }

    @Test
    void create_unknownCustomer_throwsInvalidCustomerWithoutRetry() throws Exception {
        when(ps.executeUpdate()).thenThrow(sqlError(MYSQL_FOREIGN_KEY_FAIL));

        InvalidCustomerException e = assertThrows(InvalidCustomerException.class,
            () -> repo.create(99L, AccountType.SAVINGS, new BigDecimal("150.00")));

        assertEquals("No customer exists with id 99.", e.getMessage());
        verify(ps, times(1)).executeUpdate();
        verify(conn).rollback();
        verify(conn, never()).commit();
    }

    @Test
    void create_otherSqlError_isWrapped() throws Exception {
        when(ps.executeUpdate()).thenThrow(sqlError(1));

        DataAccessException e = assertThrows(DataAccessException.class,
            () -> repo.create(7L, AccountType.SAVINGS, new BigDecimal("150.00")));

        assertEquals("Create account failed: db says no", e.getMessage());
        verify(conn).rollback();
        verify(conn, never()).commit();
    }

    @Test
    void create_ledgerInsertFails_rollsBackAndTranslatesException() throws Exception {
        SQLException boom = sqlError(1);
        when(ps.executeUpdate()).thenReturn(1).thenThrow(boom);
        when(rs.next()).thenReturn(true);
        stubAccountRow("SAVINGS", 1L, 1_234_567_890L, 7L, "150.00", CREATED);

        DataAccessException e = assertThrows(DataAccessException.class,
            () -> repo.create(7L, AccountType.SAVINGS, new BigDecimal("150.00")));

        assertSame(boom, e.getCause());
        assertEquals("Create account failed: db says no", e.getMessage());
        verify(conn).prepareStatement(contains("INSERT INTO account_transaction"));
        verify(ps, times(2)).executeUpdate();
        verify(conn).rollback();
        verify(conn, never()).commit();
        verify(conn).close();
    }

    @Test
    void create_rowCannotBeReadBack_throwsIllegalState() throws Exception {
        when(ps.executeUpdate()).thenReturn(1);
        when(rs.next()).thenReturn(false);

        DataAccessException e = assertThrows(DataAccessException.class,
            () -> repo.create(7L, AccountType.SAVINGS, new BigDecimal("150.00")));

        assertInstanceOf(InvalidAccountException.class, e.getCause());
        verify(conn).rollback();
        verify(conn, never()).commit();
        verify(conn, never()).prepareStatement(contains("INSERT INTO account_transaction"));
    }

    // findByNumber

    @Test
    void findByNumber_existing_returnsMappedAccount() throws Exception {
        when(rs.next()).thenReturn(true);
        stubAccountRow("SAVINGS", 1L, 1_234_567_890L, 7L, "150.00", CREATED);

        Account a = repo.findByNumber(1_234_567_890L);

        assertEquals(1_234_567_890L, a.accountNumber());
        verify(ps).setLong(1, 1_234_567_890L);
    }

    @Test
    void findByNumber_missing_throwsInvalidAccountNamingTheNumber() throws Exception {
        when(rs.next()).thenReturn(false);

        InvalidAccountException e = assertThrows(InvalidAccountException.class, () -> repo.findByNumber(99L));

        assertEquals("Failed to find account for number: 99", e.getMessage());
    }

    @Test
    void findByNumber_sqlError_isWrapped() throws Exception {
        when(ps.executeQuery()).thenThrow(sqlError(1));

        assertThrows(DataAccessException.class, () -> repo.findByNumber(1L));
    }

    // delete

    @Test
    void delete_emptyAccount_issuesDelete() throws Exception {
        when(rs.next()).thenReturn(true);
        stubAccountRow("CURRENT", 1L, 1_234_567_890L, 7L, "0.00", CREATED);
        when(ps.executeUpdate()).thenReturn(1);

        repo.delete(1_234_567_890L);

        verify(conn).prepareStatement(contains("FOR UPDATE"));
        verify(conn).prepareStatement("DELETE FROM account WHERE account_number = ?");
        verify(ps, times(2)).setLong(1, 1_234_567_890L);
        verify(conn).setAutoCommit(false);
        verify(conn).commit();
        verify(conn, never()).rollback();
        verify(conn).close();
    }

    @Test
    void delete_unknownAccount_throwsInvalidAccount() throws Exception {
        when(rs.next()).thenReturn(false);

        InvalidAccountException e = assertThrows(InvalidAccountException.class, () -> repo.delete(99L));

        assertEquals("Failed to find account for number: 99", e.getMessage());
        verify(conn, never()).prepareStatement(startsWith("DELETE"));
        verify(conn).rollback();
        verify(conn, never()).commit();
    }

    @Test
    void delete_accountWithBalance_throwsAccountNotEmptyAndNeverDeletes() throws Exception {
        when(rs.next()).thenReturn(true);
        stubAccountRow("CURRENT", 1L, 1_234_567_890L, 7L, "5.00", CREATED);

        AccountNotEmptyException e = assertThrows(AccountNotEmptyException.class,
            () -> repo.delete(1_234_567_890L));

        assertEquals("Account 1234567890 still has a balance of 5.00; withdraw or transfer it first.",
            e.getMessage());
        verify(conn, never()).prepareStatement(startsWith("DELETE"));
        verify(ps, never()).executeUpdate();
        verify(conn).rollback();
        verify(conn, never()).commit();
    }

    @Test
    void delete_accountWithHistory_foreignKeyViolation_throwsAccountNotEmpty() throws Exception {
        when(rs.next()).thenReturn(true);
        stubAccountRow("CURRENT", 1L, 1_234_567_890L, 7L, "0.00", CREATED);
        when(ps.executeUpdate()).thenThrow(sqlError(MYSQL_REFERENCED_ROW));

        AccountNotEmptyException e = assertThrows(AccountNotEmptyException.class,
            () -> repo.delete(1_234_567_890L));

        assertEquals("Account 1234567890 has transaction history and cannot be deleted.", e.getMessage());
        verify(conn).rollback();
        verify(conn, never()).commit();
    }

    @Test
    void delete_otherSqlError_isWrappedAsDataAccessException() throws Exception {
        when(rs.next()).thenReturn(true);
        stubAccountRow("CURRENT", 1L, 1L, 7L, "0.00", CREATED);
        SQLException boom = sqlError(1);
        when(ps.executeUpdate()).thenThrow(boom);

        DataAccessException e = assertThrows(DataAccessException.class, () -> repo.delete(1L));

        assertSame(boom, e.getCause());
        assertEquals("Delete account failed: db says no", e.getMessage());
        verify(conn).rollback();
        verify(conn, never()).commit();
    }

    // updateBalance

    @Test
    void updateBalance_locksOverridesAndSaves_returnsUpdatedAccount() throws Exception {
        when(rs.next()).thenReturn(true, false);
        stubAccountRow("CURRENT", 1L, 1_234_567_890L, 7L, "100.00", CREATED);

        Account a = repo.updateBalance(1_234_567_890L, new BigDecimal("500.00"));

        verify(conn).prepareStatement("SELECT * FROM account WHERE account_number = ? FOR UPDATE");
        verify(conn).prepareStatement("UPDATE account SET balance = ? WHERE account_id = ?");
        verify(ps).setBigDecimal(1, new BigDecimal("500.00"));
        verify(ps).setLong(2, 1L);
        verify(conn).prepareStatement(
            "INSERT INTO account_transaction (account_id, type, amount, transaction_reference) VALUES (?, ?, ?, ?)");
        verify(ps).setLong(1, 1L);
        verify(ps).setString(2, "ADJUSTMENT_UP");
        verify(ps).setBigDecimal(3, new BigDecimal("400.00"));
        ArgumentCaptor<Long> reference = ArgumentCaptor.forClass(Long.class);
        verify(ps).setLong(org.mockito.ArgumentMatchers.eq(4), reference.capture());
        assertEquals(10, String.valueOf(reference.getValue()).length());
        assertEquals(new BigDecimal("500.00"), a.balance());
        assertEquals(1L, a.accountId());
        assertEquals(1_234_567_890L, a.accountNumber());
        verify(ps).executeQuery();
        verify(conn).commit();
        verify(conn, never()).rollback();
        org.mockito.InOrder order = org.mockito.Mockito.inOrder(ps, conn);
        order.verify(ps, times(2)).executeUpdate();
        order.verify(conn).commit();
    }

    @Test
    void updateBalance_decrease_insertsAdjustmentDownWithAbsoluteDifference() throws Exception {
        when(rs.next()).thenReturn(true);
        stubAccountRow("CURRENT", 1L, 1_234_567_890L, 7L, "500.00", CREATED);

        Account a = repo.updateBalance(1_234_567_890L, new BigDecimal("125.00"));

        assertEquals(new BigDecimal("125.00"), a.balance());
        verify(conn).prepareStatement(contains("INSERT INTO account_transaction"));
        verify(ps).setLong(1, 1L);
        verify(ps).setString(2, "ADJUSTMENT_DOWN");
        verify(ps).setBigDecimal(3, new BigDecimal("375.00"));
        verify(ps, times(2)).executeUpdate();
        verify(conn).commit();
        verify(conn, never()).rollback();
    }

    @Test
    void updateBalance_sameBalanceWithDifferentScale_savesWithoutLedgerEntry() throws Exception {
        when(rs.next()).thenReturn(true);
        stubAccountRow("CURRENT", 1L, 1_234_567_890L, 7L, "100.00", CREATED);

        Account a = repo.updateBalance(1_234_567_890L, new BigDecimal("100"));

        assertEquals(new BigDecimal("100"), a.balance());
        verify(ps).setBigDecimal(1, new BigDecimal("100"));
        verify(ps).executeUpdate();
        verify(conn, never()).prepareStatement(contains("INSERT INTO account_transaction"));
        verify(conn).commit();
        verify(conn, never()).rollback();
    }

    @Test
    void updateBalance_ledgerInsertFails_rollsBackAndTranslatesException() throws Exception {
        when(rs.next()).thenReturn(true);
        stubAccountRow("CURRENT", 1L, 1_234_567_890L, 7L, "100.00", CREATED);
        SQLException boom = sqlError(1);
        when(ps.executeUpdate()).thenReturn(1).thenThrow(boom);

        DataAccessException e = assertThrows(DataAccessException.class,
            () -> repo.updateBalance(1_234_567_890L, new BigDecimal("500.00")));

        assertSame(boom, e.getCause());
        assertEquals("Update account failed: db says no", e.getMessage());
        verify(conn).prepareStatement("UPDATE account SET balance = ? WHERE account_id = ?");
        verify(conn).prepareStatement(contains("INSERT INTO account_transaction"));
        verify(ps, times(2)).executeUpdate();
        verify(conn).rollback();
        verify(conn, never()).commit();
    }

    @Test
    void updateBalance_unknownAccount_throwsInvalidAccountAndRollsBack() throws Exception {
        when(rs.next()).thenReturn(false);

        InvalidAccountException e = assertThrows(InvalidAccountException.class,
            () -> repo.updateBalance(99L, BigDecimal.ONE));

        assertEquals("Failed to find account for number: 99", e.getMessage());
        verify(ps).executeQuery();
        verify(conn, never()).prepareStatement(startsWith("UPDATE"));
        verify(conn).rollback();
        verify(conn, never()).commit();
    }

    @Test
    void updateBalance_savingsBelowMinimum_throwsIllegalArgumentAndSavesNothing() throws Exception {
        when(rs.next()).thenReturn(true);
        stubAccountRow("SAVINGS", 1L, 1_234_567_890L, 7L, "150.00", CREATED);

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
            () -> repo.updateBalance(1_234_567_890L, new BigDecimal("99")));

        assertEquals("Balance must be at least 100 for a SAVINGS account.", e.getMessage());
        verify(conn, never()).prepareStatement(startsWith("UPDATE"));
        verify(conn, never()).prepareStatement(contains("INSERT INTO account_transaction"));
        verify(ps, never()).executeUpdate();
        verify(conn).rollback();
        verify(conn, never()).commit();
    }

    @Test
    void updateBalance_sqlError_isWrappedAsDataAccessException() throws Exception {
        when(rs.next()).thenReturn(true);
        stubAccountRow("CURRENT", 1L, 1L, 7L, "0.00", CREATED);
        SQLException boom = sqlError(1);
        when(ps.executeUpdate()).thenThrow(boom);

        DataAccessException e = assertThrows(DataAccessException.class,
            () -> repo.updateBalance(1L, BigDecimal.ONE));

        assertSame(boom, e.getCause());
        assertEquals("Update account failed: db says no", e.getMessage());
        verify(conn).rollback();
        verify(conn, never()).commit();
    }

    // getBalance

    @Test
    void getBalance_existing_returnsBalanceFromDatabase() throws Exception {
        when(rs.next()).thenReturn(true);
        stubAccountRow("SAVINGS", 1L, 1_234_567_890L, 7L, "150.00", CREATED);

        assertEquals(new BigDecimal("150.00"), repo.getBalance(1_234_567_890L));
    }

    @Test
    void getBalance_unknownAccount_throwsInvalidAccount() throws Exception {
        when(rs.next()).thenReturn(false);

        assertThrows(InvalidAccountException.class, () -> repo.getBalance(99L));
    }

    @Test
    void lockByNumber_issuesSelectForUpdateOnGivenConnectionAndLeavesItOpen() throws Exception {
        long number = 1_234_567_890L;
        when(rs.next()).thenReturn(true);
        stubAccountRow("SAVINGS", 1L, number, 7L, "150.00", CREATED);

        Account account = AccountRepository.lockByNumber(conn, number);

        verify(conn).prepareStatement(contains("FOR UPDATE"));
        verify(ps).setLong(1, number);
        assertInstanceOf(SavingsAccount.class, account);
        assertEquals(1L, account.accountId());
        verify(conn, never()).close();
    }

    @Test
    void lockByNumber_unknownAccount_throwsInvalidAccount() throws Exception {
        when(rs.next()).thenReturn(false);

        InvalidAccountException e = assertThrows(InvalidAccountException.class,
            () -> AccountRepository.lockByNumber(conn, 99L));

        assertEquals("Failed to find account for number: 99", e.getMessage());
    }

    @Test
    void saveBalance_updatesBalanceByAccountId() throws Exception {
        Account account = new SavingsAccount(5L, 1_234_567_890L, 7L, new BigDecimal("42.00"), CREATED);

        AccountRepository.saveBalance(conn, account);

        verify(conn).prepareStatement("UPDATE account SET balance = ? WHERE account_id = ?");
        verify(ps).setBigDecimal(1, new BigDecimal("42.00"));
        verify(ps).setLong(2, 5L);
        verify(conn, never()).close();
    }

    // findAll

    @Test
    void findAll_returnsEveryAccountOrderedByNumber() throws Exception {
        when(rs.next()).thenReturn(true, true, false);
        stubAccountRow("SAVINGS", 1L, 1_234_567_890L, 7L, "150.00", CREATED);

        List<Account> found = repo.findAll();

        assertEquals(2, found.size());
        assertEquals(1_234_567_890L, found.get(0).accountNumber());
        verify(conn).prepareStatement("SELECT * FROM account ORDER BY account_number");
    }

    @Test
    void findAll_empty_returnsEmptyList() throws Exception {
        when(rs.next()).thenReturn(false);

        assertEquals(List.of(), repo.findAll());
    }
}
