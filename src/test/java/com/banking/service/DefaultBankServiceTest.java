package com.banking.service;

import com.banking.dto.response.AccountDTO;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.banking.dto.request.CreateAccountRequest;
import com.banking.dto.request.CreateCustomerRequest;
import com.banking.dto.response.CustomerDTO;
import com.banking.dto.request.DepositRequest;
import com.banking.dto.request.WithdrawRequest;
import com.banking.dto.request.TransferRequest;
import com.banking.dto.request.UpdateAccountBalanceRequest;
import com.banking.dto.response.TransactionDTO;
import com.banking.dto.request.UpdateCustomerRequest;
import com.banking.exception.AccountNotEmptyException;
import com.banking.exception.DuplicateCustomerException;
import com.banking.exception.InvalidCustomerException;
import com.banking.exception.InsufficientBalanceException;
import com.banking.exception.InvalidAccountException;
import com.banking.model.Account.AccountType;
import com.banking.database.connection.ConnectionProvider;
import com.banking.model.Customer;
import com.banking.model.SavingsAccount;
import com.banking.model.Transaction;
import com.banking.model.Transaction.TransactionType;
import com.banking.repository.AccountRepository;
import com.banking.repository.CustomerRepository;
import com.banking.repository.TransactionRepository;

/** Tests DefaultBankService' DTO handling against mocked repositories. */
@ExtendWith(MockitoExtension.class)
class DefaultBankServiceTest {

    private static final Instant CREATED = Instant.parse("2026-01-01T00:00:00Z");

    @Mock CustomerRepository customers;
    @Mock AccountRepository accounts;
    @Mock TransactionRepository transactions;

    DefaultBankService ops;

    @BeforeEach
    void setUp() {
        ops = new DefaultBankService(customers, accounts, transactions);
    }

    private static SavingsAccount savings() {
        return new SavingsAccount(1L, 1234567890L, 7L, new BigDecimal("150.00"), CREATED);
    }

    private static AccountDTO savingsDto() {
        return new AccountDTO(1234567890L, 7L, AccountType.SAVINGS, new BigDecimal("150.00"), CREATED);
    }

    // Customers
    @Test
    void createCustomer_delegatesToRepositoryAndReturnsDto() {
        when(customers.create("Ada", "ada@x.com", "555")).thenReturn(new Customer(5L, "Ada", "ada@x.com", "555"));

        CustomerDTO result = ops.createCustomer(new CreateCustomerRequest("Ada", "ada@x.com", "555"));

        assertEquals(new CustomerDTO(5L, "Ada", "ada@x.com", "555"), result);
    }

    @Test
    void updateCustomer_delegatesAndReturnsDto() {
        when(customers.update(5L, "Ada", "ada@x.com", "555")).thenReturn(new Customer(5L, "Ada", "ada@x.com", "555"));

        CustomerDTO result = ops.updateCustomer(new UpdateCustomerRequest(5L, "Ada", "ada@x.com", "555"));

        assertEquals(new CustomerDTO(5L, "Ada", "ada@x.com", "555"), result);
    }

    @Test
    void getCustomerDetails_returnsDto() {
        when(customers.findById(5L)).thenReturn(new Customer(5L, "Ada", "ada@x.com", "555"));

        assertEquals(new CustomerDTO(5L, "Ada", "ada@x.com", "555"), ops.getCustomerDetails(5L));
    }

    @Test
    void deleteCustomer_delegatesToRepository() {
        ops.deleteCustomer(5L);

        verify(customers).delete(5L);
    }

    @Test
    void getCustomerDetails_unknownCustomer_propagatesInvalidCustomer() {
        InvalidCustomerException failure = InvalidCustomerException.noSuchCustomer(5L);
        when(customers.findById(5L)).thenThrow(failure);

        assertSame(failure, assertThrows(InvalidCustomerException.class,
            () -> ops.getCustomerDetails(5L)));
    }

    @Test
    void createCustomer_duplicateEmail_propagates() {
        when(customers.create("Ada", "ada@x.com", null)).thenThrow(new DuplicateCustomerException("dup", null));

        assertThrows(DuplicateCustomerException.class,
            () -> ops.createCustomer(new CreateCustomerRequest("Ada", "ada@x.com", null)));
    }

    @Test
    void updateCustomer_unknownCustomer_propagatesInvalidCustomer() {
        InvalidCustomerException failure = InvalidCustomerException.noSuchCustomer(5L);
        when(customers.update(5L, "Ada", null, null)).thenThrow(failure);

        assertSame(failure, assertThrows(InvalidCustomerException.class,
            () -> ops.updateCustomer(new UpdateCustomerRequest(5L, "Ada", null, null))));
    }

    @Test
    void updateCustomer_duplicateEmail_propagates() {
        DuplicateCustomerException failure = new DuplicateCustomerException("dup", null);
        when(customers.update(5L, "Ada", "ada@x.com", null)).thenThrow(failure);

        assertSame(failure, assertThrows(DuplicateCustomerException.class,
            () -> ops.updateCustomer(new UpdateCustomerRequest(5L, "Ada", "ada@x.com", null))));
    }

    @Test
    void deleteCustomer_withAccounts_propagatesInvalidCustomer() {
        InvalidCustomerException failure = new InvalidCustomerException(
            "Customer 5 still has accounts; delete them first.");
        doThrow(failure).when(customers).delete(5L);

        assertSame(failure, assertThrows(InvalidCustomerException.class,
            () -> ops.deleteCustomer(5L)));
    }

    @Test
    void listAccounts_mapsEveryAccountToDto() {
        when(accounts.findAll()).thenReturn(List.of(savings()));

        assertEquals(List.of(savingsDto()), ops.listAccounts());
        verify(accounts).findAll();
    }

    @Test
    void listAccounts_noAccounts_returnsEmptyList() {
        when(accounts.findAll()).thenReturn(List.of());

        assertEquals(List.of(), ops.listAccounts());
        verify(accounts).findAll();
    }

    @Test
    void listCustomers_mapsEveryCustomerToDto() {
        when(customers.findAll()).thenReturn(List.of(
            new Customer(5L, "Ada", "ada@x.com", "555"),
            new Customer(6L, "Grace", null, "556")));

        assertEquals(List.of(
            new CustomerDTO(5L, "Ada", "ada@x.com", "555"),
            new CustomerDTO(6L, "Grace", null, "556")), ops.listCustomers());
        verify(customers).findAll();
    }

    @Test
    void listCustomers_noCustomers_returnsEmptyList() {
        when(customers.findAll()).thenReturn(List.of());

        assertEquals(List.of(), ops.listCustomers());
        verify(customers).findAll();
    }

    // Accounts
    @Test
    void createAccount_delegatesAndReturnsDto() {
        when(accounts.create(7L, AccountType.SAVINGS, new BigDecimal("150.00"))).thenReturn(savings());

        AccountDTO result = ops.createAccount(
            new CreateAccountRequest(7L, AccountType.SAVINGS, new BigDecimal("150.00")));

        assertEquals(savingsDto(), result);
    }

    @Test
    void getAccountDetails_returnsDto() throws InvalidAccountException {
        when(accounts.findByNumber(1234567890L)).thenReturn(savings());

        assertEquals(savingsDto(), ops.getAccountDetails(1234567890L));
    }

    @Test
    void updateAccount_delegatesToUpdateBalanceAndMapsDto() throws InvalidAccountException {
        when(accounts.updateBalance(1234567890L, new BigDecimal("150.00"))).thenReturn(savings());

        assertEquals(savingsDto(), ops.updateAccount(new UpdateAccountBalanceRequest(1234567890L, new BigDecimal("150.00"))));
        verify(accounts).updateBalance(1234567890L, new BigDecimal("150.00"));
    }

    @Test
    void getAccountDetails_unknownAccount_propagatesInvalidAccount() throws InvalidAccountException {
        when(accounts.findByNumber(99L)).thenThrow(new InvalidAccountException("nope"));

        assertThrows(InvalidAccountException.class, () -> ops.getAccountDetails(99L));
    }

    @Test
    void getBalance_delegatesToRepository() throws InvalidAccountException {
        when(accounts.getBalance(1234567890L)).thenReturn(new BigDecimal("150.00"));

        assertEquals(new BigDecimal("150.00"), ops.getBalance(1234567890L));
    }

    @Test
    void getBalance_unknownAccount_propagatesInvalidAccount() throws InvalidAccountException {
        when(accounts.getBalance(99L)).thenThrow(new InvalidAccountException("nope"));

        assertThrows(InvalidAccountException.class, () -> ops.getBalance(99L));
    }

    @Test
    void deleteAccount_delegatesToRepository() throws InvalidAccountException {
        ops.deleteAccount(1234567890L);

        verify(accounts).delete(1234567890L);
    }

    @Test
    void deleteAccount_unknownAccount_propagatesInvalidAccount() throws InvalidAccountException {
        doThrow(new InvalidAccountException("nope")).when(accounts).delete(99L);

        assertThrows(InvalidAccountException.class, () -> ops.deleteAccount(99L));
    }

    @Test
    void deleteAccount_notEmpty_propagatesAccountNotEmpty() throws InvalidAccountException {
        AccountNotEmptyException failure = new AccountNotEmptyException(
            "Account 1 has transaction history and cannot be deleted.");
        doThrow(failure).when(accounts).delete(1L);

        assertSame(failure, assertThrows(AccountNotEmptyException.class,
            () -> ops.deleteAccount(1L)));
    }

    // Money movement
    @Test
    void deposit_delegatesToTransactionRepository() throws InvalidAccountException {
        ops.deposit(new DepositRequest(1234567890L, new BigDecimal("25.00")));

        verify(transactions).deposit(1234567890L, new BigDecimal("25.00"));
        verifyNoInteractions(accounts, customers);
    }

    @Test
    void deposit_unknownAccount_propagatesInvalidAccount() throws InvalidAccountException {
        doThrow(new InvalidAccountException("nope")).when(transactions).deposit(eq(99L), any());

        assertThrows(InvalidAccountException.class, () -> ops.deposit(new DepositRequest(99L, BigDecimal.TEN)));
    }

    @Test
    void withdraw_delegatesToTransactionRepository() throws Exception {
        ops.withdraw(new WithdrawRequest(1234567890L, new BigDecimal("25.00")));

        verify(transactions).withdraw(1234567890L, new BigDecimal("25.00"));
    }

    @Test
    void withdraw_insufficientFunds_propagatesInsufficientBalance() throws Exception {
        InsufficientBalanceException failure = new InsufficientBalanceException("too much");
        doThrow(failure).when(transactions).withdraw(eq(1L), any());

        assertSame(failure, assertThrows(InsufficientBalanceException.class,
            () -> ops.withdraw(new WithdrawRequest(1L, BigDecimal.TEN))));
    }

    @Test
    void withdraw_unknownAccount_propagatesInvalidAccount() throws Exception {
        InvalidAccountException failure = new InvalidAccountException("nope");
        doThrow(failure).when(transactions).withdraw(eq(99L), any());

        assertSame(failure, assertThrows(InvalidAccountException.class,
            () -> ops.withdraw(new WithdrawRequest(99L, BigDecimal.TEN))));
    }

    @Test
    void updateAccount_unknownAccount_propagatesInvalidAccount() throws InvalidAccountException {
        InvalidAccountException failure = new InvalidAccountException("nope");
        when(accounts.updateBalance(99L, BigDecimal.TEN)).thenThrow(failure);

        assertSame(failure, assertThrows(InvalidAccountException.class,
            () -> ops.updateAccount(new UpdateAccountBalanceRequest(99L, BigDecimal.TEN))));
    }

    @Test
    void transfer_delegatesBothAccountsAndAmount() throws Exception {
        ops.transfer(new TransferRequest(111L, 222L, new BigDecimal("5.00")));

        verify(transactions).transfer(111L, 222L, new BigDecimal("5.00"));
    }

    @Test
    void transfer_insufficientFunds_propagates() throws Exception {
        doThrow(new InsufficientBalanceException("no")).when(transactions).transfer(eq(1L), eq(2L), any());

        assertThrows(InsufficientBalanceException.class, () -> ops.transfer(new TransferRequest(1L, 2L, BigDecimal.TEN)));
    }

    @Test
    void transfer_unknownAccount_propagatesInvalidAccount() throws Exception {
        doThrow(new InvalidAccountException("no")).when(transactions).transfer(eq(1L), eq(2L), any());

        assertThrows(InvalidAccountException.class, () -> ops.transfer(new TransferRequest(1L, 2L, BigDecimal.TEN)));
    }

    @Test
    void repositoryRuntimeFailure_isNotSwallowed() throws Exception {
        doThrow(new IllegalStateException("db down")).when(transactions).deposit(eq(1L), any());

        assertEquals("db down", assertThrows(IllegalStateException.class,
            () -> ops.deposit(new DepositRequest(1L, BigDecimal.TEN))).getMessage());
    }

    @Test
    void failedMoneyMovement_neverTouchesOtherRepositories() throws Exception {
        doThrow(new IllegalStateException("db down")).when(transactions).deposit(eq(1L), any());

        assertThrows(IllegalStateException.class, () -> ops.deposit(new DepositRequest(1L, BigDecimal.TEN)));

        verify(accounts, never()).updateBalance(org.mockito.ArgumentMatchers.anyLong(), any());
    }

    @Test
    void constructor_withoutDependencies_isUnavailable() {
        assertThrows(NoSuchMethodException.class, () -> DefaultBankService.class.getConstructor());
    }

    @Test
    void connectionProviderConstructor_buildsWorkingInstance() {
        ConnectionProvider provider = () -> { throw new java.sql.SQLException("unused"); };

        // Construction must not open a connection.
        new DefaultBankService(provider);
    }

    // Transaction history
    @Test
    void listTransactions_delegatesAndMapsToDtosInOrder() throws InvalidAccountException {
        when(transactions.findByAccountNumber(1234567890L)).thenReturn(List.of(
            new Transaction(2L, 1L, TransactionType.WITHDRAW, new BigDecimal("5.00"), 22L, CREATED),
            new Transaction(1L, 1L, TransactionType.DEPOSIT, new BigDecimal("10.00"), 11L, CREATED)));

        assertEquals(List.of(
            new TransactionDTO(TransactionType.WITHDRAW, new BigDecimal("5.00"), 22L, CREATED),
            new TransactionDTO(TransactionType.DEPOSIT, new BigDecimal("10.00"), 11L, CREATED)),
            ops.listTransactions(1234567890L));
    }

    @Test
    void listTransactions_unknownAccount_propagatesInvalidAccount() throws InvalidAccountException {
        when(transactions.findByAccountNumber(99L)).thenThrow(new InvalidAccountException("nope"));

        assertThrows(InvalidAccountException.class, () -> ops.listTransactions(99L));
    }

    @Test
    void listAllTransactions_mapsEveryEntryToDtoInOrder() {
        when(transactions.findAll()).thenReturn(List.of(
            new Transaction(2L, 1L, TransactionType.WITHDRAW, new BigDecimal("5.00"), 22L, CREATED),
            new Transaction(1L, 2L, TransactionType.DEPOSIT, new BigDecimal("10.00"), 11L, CREATED)));

        assertEquals(List.of(
            new TransactionDTO(TransactionType.WITHDRAW, new BigDecimal("5.00"), 22L, CREATED),
            new TransactionDTO(TransactionType.DEPOSIT, new BigDecimal("10.00"), 11L, CREATED)),
            ops.listAllTransactions());
    }

    @Test
    void listAllTransactions_none_returnsEmptyList() {
        when(transactions.findAll()).thenReturn(List.of());

        assertEquals(List.of(), ops.listAllTransactions());
    }
}
