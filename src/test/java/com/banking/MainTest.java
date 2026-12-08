package com.banking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Scanner;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.banking.service.BankService;
import com.banking.dto.AccountDTO;
import com.banking.dto.CreateAccountRequest;
import com.banking.dto.CreateCustomerRequest;
import com.banking.dto.CustomerDTO;
import com.banking.dto.DepositRequest;
import com.banking.dto.WithdrawRequest;
import com.banking.dto.TransferRequest;
import com.banking.dto.UpdateAccountBalanceRequest;
import com.banking.dto.UpdateCustomerRequest;
import com.banking.exception.DataAccessException;
import com.banking.exception.InsufficientBalanceException;
import com.banking.exception.InvalidAccountException;
import com.banking.exception.DuplicateCustomerException;
import com.banking.model.Account.AccountType;
import com.banking.utility.InputUtility;

/**
 * Tests the REPL/dispatch logic in Main against a mocked BankService.
 * Needs Main to accept a BankService (instead of the static `bo` field set to null)
 * and InputUtility to be able to read scripted input.
 */
@ExtendWith(MockitoExtension.class)
class MainTest {

    @Mock BankService bank;

    private final PrintStream originalOut = System.out;
    private ByteArrayOutputStream out;

    @BeforeEach
    void captureOutput() {
        out = new ByteArrayOutputStream();
        System.setOut(new PrintStream(out));
    }

    @AfterEach
    void restore() {
        System.setOut(originalOut);
        InputUtility.setScanner(new Scanner(System.in));
    }

    private static void script(String input) {
        InputUtility.setScanner(new Scanner(input));
    }

    @Test
    void createAccount_callsBankCreateAccountWithParsedInput() {
        script("7\n1\n150.00\n"); // customer 7, menu choice 1 = SAVINGS, deposit 150.00
        when(bank.createAccount(any())).thenReturn(
            new AccountDTO(1234567890L, 7L, AccountType.SAVINGS, new BigDecimal("150.00"), Instant.EPOCH));

        Main.dispatch(Main.BANK_OP.CREATE_ACCOUNT, bank);

        ArgumentCaptor<CreateAccountRequest> captor = ArgumentCaptor.forClass(CreateAccountRequest.class);
        verify(bank).createAccount(captor.capture());
        assertEquals(new CreateAccountRequest(7L, AccountType.SAVINGS, new BigDecimal("150.00")), captor.getValue());
        assertTrue(out.toString().contains("Created:"));
    }

    @Test
    void createAccount_bankFailure_printsErrorAndContinues() {
        script("7\n1\n150.00\n");
        when(bank.createAccount(any())).thenThrow(new IllegalStateException("No customer exists with id 7."));

        assertDoesNotThrow(() -> Main.dispatch(Main.BANK_OP.CREATE_ACCOUNT, bank));

        assertTrue(out.toString().contains("Error creating account: No customer exists with id 7."));
    }

    @Test
    void createAccount_dataAccessFailure_printsErrorAndContinues() {
        script("7\n1\n150.00\n");
        when(bank.createAccount(any())).thenThrow(new DataAccessException("Create account failed: db says no"));

        assertDoesNotThrow(() -> Main.dispatch(Main.BANK_OP.CREATE_ACCOUNT, bank));

        assertTrue(out.toString().contains("Error creating account: Create account failed: db says no"));
    }

    @Test
    void createAccount_bankReturnsNull_reportsNotCreated() {
        script("7\n1\n0\n");

        Main.dispatch(Main.BANK_OP.CREATE_ACCOUNT, bank);

        assertTrue(out.toString().contains("Account was not created."));
    }

    @Test
    void createAccount_invalidInputIsRepromptedBeforeCallingBank() {
        script("abc\n7\n9\n2\n-5\n20\n"); // bad id, id, bad menu choice, CURRENT, negative deposit, 20
        when(bank.createAccount(any())).thenReturn(
            new AccountDTO(1L, 7L, AccountType.CURRENT, new BigDecimal("20"), Instant.EPOCH));

        Main.dispatch(Main.BANK_OP.CREATE_ACCOUNT, bank);

        verify(bank).createAccount(new CreateAccountRequest(7L, AccountType.CURRENT, new BigDecimal("20")));
    }

    // The flows below are not implemented in Main.dispatch yet; the tests describe the intended behavior.
    // Assumed prompt order: account number(s) first, then amount.

    @Test
    void deposit_callsBankDeposit() throws Exception {
        script("1234567890\n25.00\n");

        Main.dispatch(Main.BANK_OP.DEPOSIT_FUNDS, bank);

        verify(bank).deposit(new DepositRequest(1234567890L, new BigDecimal("25.00")));
    }

    @Test
    void deposit_invalidAccount_reportsErrorAndContinues() throws Exception {
        script("99\n25.00\n");
        doThrow(new InvalidAccountException("Failed to find account for number: 99"))
            .when(bank).deposit(any());

        assertDoesNotThrow(() -> Main.dispatch(Main.BANK_OP.DEPOSIT_FUNDS, bank));

        assertTrue(out.toString().contains("Failed to find account for number: 99"));
    }

    @Test
    void withdraw_callsBankWithdraw() throws Exception {
        script("1234567890\n25.00\n");

        Main.dispatch(Main.BANK_OP.WITHDRAW_FUNDS, bank);

        verify(bank).withdraw(new WithdrawRequest(1234567890L, new BigDecimal("25.00")));
    }

    @Test
    void withdraw_insufficientBalance_reportsErrorAndContinues() throws Exception {
        script("1234567890\n1000\n");
        doThrow(new InsufficientBalanceException("Insufficient funds for withdrawal."))
            .when(bank).withdraw(any());

        assertDoesNotThrow(() -> Main.dispatch(Main.BANK_OP.WITHDRAW_FUNDS, bank));

        assertTrue(out.toString().contains("Insufficient funds for withdrawal."));
    }

    @Test
    void transfer_callsBankTransferWithBothAccounts() throws Exception {
        script("111\n222\n5.00\n");

        Main.dispatch(Main.BANK_OP.TRANSFER_FUNDS, bank);

        verify(bank).transfer(new TransferRequest(111L, 222L, new BigDecimal("5.00")));
    }

    @Test
    void transfer_insufficientBalance_reportsErrorAndContinues() throws Exception {
        script("111\n222\n5.00\n");
        doThrow(new InsufficientBalanceException("Insufficient funds for withdrawal."))
            .when(bank).transfer(any());

        assertDoesNotThrow(() -> Main.dispatch(Main.BANK_OP.TRANSFER_FUNDS, bank));

        assertTrue(out.toString().contains("Insufficient funds for withdrawal."));
    }

    @Test
    void getAccount_printsAccountDetails() throws Exception {
        script("1234567890\n");
        when(bank.getAccountDetails(1234567890L)).thenReturn(
            new AccountDTO(1234567890L, 7L, AccountType.SAVINGS, new BigDecimal("150.00"), Instant.EPOCH));

        Main.dispatch(Main.BANK_OP.READ_ACCOUNT, bank);

        assertTrue(out.toString().contains("1234567890"));
        assertTrue(out.toString().contains("150.00"));
    }

    @Test
    void getAccount_invalidAccount_reportsErrorAndContinues() throws Exception {
        script("99\n");
        when(bank.getAccountDetails(99L)).thenThrow(new InvalidAccountException("Failed to find account for number: 99"));

        assertDoesNotThrow(() -> Main.dispatch(Main.BANK_OP.READ_ACCOUNT, bank));

        assertTrue(out.toString().contains("Failed to find account for number: 99"));
    }

    @Test
    void updateAccount_callsBankUpdateAccountWithNewBalance() throws Exception {
        script("1234567890\n500.00\n");
        when(bank.updateAccount(any())).thenReturn(
            new AccountDTO(1234567890L, 7L, AccountType.SAVINGS, new BigDecimal("500.00"), Instant.EPOCH));

        Main.dispatch(Main.BANK_OP.UPDATE_ACCOUNT, bank);

        verify(bank).updateAccount(new UpdateAccountBalanceRequest(1234567890L, new BigDecimal("500.00")));
    }

    @Test
    void deleteAccount_callsBankDeleteAccount() throws Exception {
        script("1234567890\n");

        Main.dispatch(Main.BANK_OP.DELETE_ACCOUNT, bank);

        verify(bank).deleteAccount(1234567890L);
    }

    @Test
    void deleteAccount_invalidAccount_reportsErrorAndContinues() throws Exception {
        script("99\n");
        doThrow(new InvalidAccountException("Failed to find account for number: 99")).when(bank).deleteAccount(99L);

        assertDoesNotThrow(() -> Main.dispatch(Main.BANK_OP.DELETE_ACCOUNT, bank));

        assertTrue(out.toString().contains("Failed to find account for number: 99"));
    }

    // Customers

    @Test
    void readCustomer_printsCustomer() {
        script("5\n");
        when(bank.getCustomerDetails(5L)).thenReturn(new CustomerDTO(5L, "Ada", "ada@x.com", "555"));

        Main.dispatch(Main.BANK_OP.READ_CUSTOMER, bank);

        assertTrue(out.toString().contains("Ada"));
    }

    @Test
    void readCustomer_notFound_reportsNotFound() {
        script("5\n");
        when(bank.getCustomerDetails(5L)).thenReturn(null);

        Main.dispatch(Main.BANK_OP.READ_CUSTOMER, bank);

        assertTrue(out.toString().toLowerCase().contains("not found"));
    }

    @Test
    void updateCustomer_callsBankUpdateCustomer() {
        script("5\nAda L\nada@x.com\n555\n");
        when(bank.updateCustomer(any())).thenReturn(new CustomerDTO(5L, "Ada L", "ada@x.com", "555"));

        Main.dispatch(Main.BANK_OP.UPDATE_CUSTOMER, bank);

        verify(bank).updateCustomer(new UpdateCustomerRequest(5L, "Ada L", "ada@x.com", "555"));
    }

    @Test
    void deleteCustomer_callsBankDeleteCustomer() {
        script("5\n");

        Main.dispatch(Main.BANK_OP.DELETE_CUSTOMER, bank);

        verify(bank).deleteCustomer(5L);
    }

    @Test
    void createCustomer_callsBankCreateCustomer() {
        script("Ada\nada@x.com\n555\n");
        when(bank.createCustomer(any())).thenReturn(new CustomerDTO(5L, "Ada", "ada@x.com", "555"));

        Main.dispatch(Main.BANK_OP.CREATE_CUSTOMER, bank);

        ArgumentCaptor<CreateCustomerRequest> captor = ArgumentCaptor.forClass(CreateCustomerRequest.class);
        verify(bank).createCustomer(captor.capture());
        assertEquals(new CreateCustomerRequest("Ada", "ada@x.com", "555"), captor.getValue());
        assertTrue(out.toString().contains("Created:"));
    }

    @Test
    void createCustomer_invalidInput_printsErrorAndDoesNotCallBank() {
        script("\n\n\n"); // blank name

        Main.dispatch(Main.BANK_OP.CREATE_CUSTOMER, bank);

        assertTrue(out.toString().contains("Failed to create customer: Customer name is required."));
        verifyNoInteractions(bank);
    }

    @Test
    void createCustomer_duplicateEmail_printsErrorAndContinues() {
        script("Ada\nada@x.com\n555\n");
        when(bank.createCustomer(any())).thenThrow(new DuplicateCustomerException(
            "A customer with email 'ada@x.com' already exists.", null));

        assertDoesNotThrow(() -> Main.dispatch(Main.BANK_OP.CREATE_CUSTOMER, bank));

        assertTrue(out.toString().contains("A customer with email 'ada@x.com' already exists."));
    }

    @Test
    void createCustomer_bankReturnsNull_reportsNotCreated() {
        script("Ada\n\n\n");

        Main.dispatch(Main.BANK_OP.CREATE_CUSTOMER, bank);

        assertTrue(out.toString().contains("Customer was not created."));
    }

    // Menu navigation (replHelper)

    @Test
    void replHelper_accountMenuChoices_mapToExpectedOps() {
        assertEquals(Main.BANK_OP.CREATE_ACCOUNT, menu("1\n1\n"));
        assertEquals(Main.BANK_OP.UPDATE_ACCOUNT, menu("1\n2\n"));
        assertEquals(Main.BANK_OP.READ_ACCOUNT, menu("1\n3\n"));
        assertEquals(Main.BANK_OP.DELETE_ACCOUNT, menu("1\n4\n"));
    }

    @Test
    void replHelper_fundsMenuChoices_mapToExpectedOps() {
        assertEquals(Main.BANK_OP.TRANSFER_FUNDS, menu("2\n1\n"));
        assertEquals(Main.BANK_OP.WITHDRAW_FUNDS, menu("2\n2\n"));
        assertEquals(Main.BANK_OP.DEPOSIT_FUNDS, menu("2\n3\n"));
    }

    @Test
    void replHelper_customerMenuChoices_mapToExpectedOps() {
        assertEquals(Main.BANK_OP.CREATE_CUSTOMER, menu("3\n1\n"));
        assertEquals(Main.BANK_OP.UPDATE_CUSTOMER, menu("3\n2\n"));
        assertEquals(Main.BANK_OP.READ_CUSTOMER, menu("3\n3\n"));
        assertEquals(Main.BANK_OP.DELETE_CUSTOMER, menu("3\n4\n"));
        assertEquals(Main.BANK_OP.LIST_CUSTOMERS, menu("3\n5\n"));
    }

    @Test
    void replHelper_goBack_returnsToTopMenu() {
        // account menu -> back (5), funds menu -> back (4), customer menu -> back (6), then deposit
        assertEquals(Main.BANK_OP.DEPOSIT_FUNDS, menu("1\n5\n2\n4\n3\n6\n2\n3\n"));
    }

    @Test
    void replHelper_invalidChoices_areRepromptedWithMessage() {
        assertEquals(Main.BANK_OP.CREATE_ACCOUNT, menu("9\n1\n7\n1\n"));
        String printed = out.toString();
        assertTrue(printed.contains("Error: choice needs to be between 1-3"));
        assertTrue(printed.contains("Error: expected 1-5"));
    }

    private Main.BANK_OP menu(String input) {
        script(input);
        return Main.replHelper();
    }

    @Test
    void runOnce_choosesOperationThenDispatchesToBank() {
        script("3\n1\nAda\nada@x.com\n555\n");
        when(bank.createCustomer(any())).thenReturn(new CustomerDTO(5L, "Ada", "ada@x.com", "555"));

        Main.runOnce(bank);

        verify(bank).createCustomer(new CreateCustomerRequest("Ada", "ada@x.com", "555"));
    }

    // describe

    @Test
    void describe_noCause_returnsMessage() {
        assertEquals("boom", Main.describe(new IllegalStateException("boom")));
    }

    @Test
    void describe_causeAddsInfo_appendsRootCause() {
        Exception e = new IllegalStateException("Create failed", new RuntimeException("Connection refused"));

        assertEquals("Create failed (cause: Connection refused)", Main.describe(e));
    }

    @Test
    void describe_causeAlreadyInMessage_notDuplicated() {
        Exception e = new IllegalStateException("Create failed: Connection refused",
            new RuntimeException("Connection refused"));

        assertEquals("Create failed: Connection refused", Main.describe(e));
    }

    @Test
    void describe_nullMessageAndNoCause_returnsNull() {
        assertNull(Main.describe(new IllegalStateException()));
    }
}
