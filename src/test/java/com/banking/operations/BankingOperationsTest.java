package com.banking.operations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.banking.dto.AccountDTO;
import com.banking.dto.CreateAccountRequest;
import com.banking.dto.CreateCustomerRequest;
import com.banking.dto.CustomerDTO;
import com.banking.dto.UpdateCustomerRequest;
import com.banking.exception.InvalidAccountException;
import com.banking.model.Account.AccountType;
import com.banking.model.Customer;
import com.banking.model.SavingsAccount;
import com.banking.repository.AccountRepository;
import com.banking.repository.CustomerRepository;
import com.banking.repository.TransactionRepository;

/** Tests BankingOperations' DTO handling against mocked repositories. */
@ExtendWith(MockitoExtension.class)
class BankingOperationsTest {

    private static final Instant CREATED = Instant.parse("2026-01-01T00:00:00Z");

    @Mock CustomerRepository customers;
    @Mock AccountRepository accounts;
    @Mock TransactionRepository transactions;

    BankingOperations ops;

    @BeforeEach
    void setUp() {
        ops = new BankingOperations(customers, accounts, transactions);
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
    void createCustomer_invalidRequest_neverReachesRepository() {
        assertThrows(IllegalArgumentException.class, () -> new CreateCustomerRequest("", null, null));

        verifyNoInteractions(customers);
    }

    @Test @Disabled("TODO")
    void deleteCustomer_executesDelete() { }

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
    void updateAccount_returnsDto() throws InvalidAccountException {
        when(accounts.updateBalance(1234567890L, new BigDecimal("150.00"))).thenReturn(savings());

        assertEquals(savingsDto(), ops.updateAccount(1234567890L, new BigDecimal("150.00")));
    }

    @Test
    void getAccountDetails_unknownAccount_propagatesInvalidAccount() throws InvalidAccountException {
        when(accounts.findByNumber(99L)).thenThrow(new InvalidAccountException("nope"));

        assertThrows(InvalidAccountException.class, () -> ops.getAccountDetails(99L));
    }

    @Test @Disabled("TODO")
    void getBalance_readsBalanceFromResultSet() { }

    @Test @Disabled("TODO")
    void deleteAccount_unknownAccount_throwsInvalidAccount() { }

    // Money movement
    @Test @Disabled("TODO")
    void deposit_updatesBalanceAndRecordsTransaction() { }

    @Test @Disabled("TODO")
    void withdraw_insufficientFunds_throwsInsufficientBalance() { }

    @Test @Disabled("TODO")
    void transfer_success_commits() { }

    @Test @Disabled("TODO")
    void transfer_secondUpdateFails_rollsBack() { }

    @Test @Disabled("TODO")
    void anyOperation_sqlException_isHandledOrWrapped() { }
}
