package com.banking.cli.flow;

import com.banking.cli.ConsoleInput;
import com.banking.dto.request.CreateAccountRequest;
import com.banking.dto.request.UpdateAccountBalanceRequest;
import com.banking.dto.response.AccountDTO;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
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
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.banking.exception.AccountNotEmptyException;
import com.banking.exception.InvalidAccountException;
import com.banking.model.Account.AccountType;
import com.banking.service.BankService;

@ExtendWith(MockitoExtension.class)
class AccountFlowsTest {
    @Mock BankService bank;

    private final PrintStream originalOut = System.out;
    private ByteArrayOutputStream out;
    private AccountFlows flows;

    @BeforeEach
    void captureOutput() {
        out = new ByteArrayOutputStream();
        System.setOut(new PrintStream(out));
        flows = new AccountFlows(bank);
    }

    @AfterEach
    void restore() {
        System.setOut(originalOut);
        ConsoleInput.setScanner(new Scanner(System.in));
    }

    private static void script(String input) {
        ConsoleInput.setScanner(new Scanner(input));
    }

    private static AccountDTO account(String balance) {
        return new AccountDTO(1234567890L, 7L, AccountType.SAVINGS,
            new BigDecimal(balance), Instant.EPOCH);
    }

    @Test
    void create_callsBankWithParsedInput() {
        script("7\n1\n150.00\n");
        when(bank.createAccount(any())).thenReturn(account("150.00"));

        flows.create();

        verify(bank).createAccount(new CreateAccountRequest(7L, AccountType.SAVINGS, new BigDecimal("150.00")));
        assertTrue(out.toString().contains(String.join(System.lineSeparator(),
            "    Account created",
            "      Account number: 1234567890",
            "      Customer ID:    7",
            "      Type:           SAVINGS",
            "      Balance:        150.00",
            "      Opened:         1970-01-01T00:00:00Z")));
    }

    @Test
    void create_bankFailure_printsErrorAndContinues() {
        script("7\n1\n150.00\n");
        when(bank.createAccount(any())).thenThrow(new IllegalStateException("No customer exists with id 7."));

        assertDoesNotThrow(flows::create);

        assertTrue(out.toString().contains("Error: No customer exists with id 7."));
    }

    @Test
    void create_invalidInputIsRepromptedBeforeCallingBank() {
        script("abc\n7\n9\n2\n-5\n20\n");
        when(bank.createAccount(any())).thenReturn(
            new AccountDTO(1L, 7L, AccountType.CURRENT, new BigDecimal("20"), Instant.EPOCH));

        flows.create();

        verify(bank).createAccount(new CreateAccountRequest(7L, AccountType.CURRENT, new BigDecimal("20")));
    }

    @Test
    void create_threeDecimalDeposit_isRepromptedImmediately() {
        script("7\n2\n10.005\n10.00\n");
        when(bank.createAccount(any())).thenReturn(
            new AccountDTO(1L, 7L, AccountType.CURRENT, new BigDecimal("10.00"), Instant.EPOCH));

        flows.create();

        assertTrue(out.toString().contains("Amount can have at most 2 decimal places."));
        verify(bank).createAccount(new CreateAccountRequest(7L, AccountType.CURRENT, new BigDecimal("10.00")));
    }

    @Test
    void read_printsAccountDetails() throws Exception {
        script("1234567890\n");
        when(bank.getAccountDetails(1234567890L)).thenReturn(account("150.00"));

        flows.read();

        verify(bank).getAccountDetails(1234567890L);
        assertTrue(out.toString().contains("1234567890"));
        assertTrue(out.toString().contains("150.00"));
    }

    @Test
    void read_invalidAccount_printsErrorAndContinues() throws Exception {
        script("99\n");
        when(bank.getAccountDetails(99L))
            .thenThrow(new InvalidAccountException("Failed to find account for number: 99"));

        assertDoesNotThrow(flows::read);

        assertTrue(out.toString().contains("Error: Failed to find account for number: 99"));
    }

    @Test
    void update_callsBankWithNewBalance() throws Exception {
        script("1234567890\n500.00\n");
        when(bank.updateAccount(any())).thenReturn(account("500.00"));

        flows.update();

        verify(bank).updateAccount(new UpdateAccountBalanceRequest(1234567890L, new BigDecimal("500.00")));
        assertTrue(out.toString().contains(String.join(System.lineSeparator(),
            "    Account updated",
            "      Account number: 1234567890",
            "      Customer ID:    7",
            "      Type:           SAVINGS",
            "      Balance:        500.00",
            "      Opened:         1970-01-01T00:00:00Z")));
    }

    @Test
    void update_ruleViolationFromBank_printsError() throws Exception {
        script("1234567890\n50.00\n");
        when(bank.updateAccount(any())).thenThrow(
            new IllegalArgumentException("Balance must be at least 100 for a SAVINGS account."));

        assertDoesNotThrow(flows::update);

        assertTrue(out.toString().contains("Error: Balance must be at least 100 for a SAVINGS account."));
    }

    @Test
    void update_threeDecimalBalance_isRepromptedImmediately() throws Exception {
        script("1234567890\n10.005\n150.00\n");
        when(bank.updateAccount(any())).thenReturn(account("150.00"));

        flows.update();

        assertTrue(out.toString().contains("Amount can have at most 2 decimal places."));
        verify(bank).updateAccount(new UpdateAccountBalanceRequest(1234567890L, new BigDecimal("150.00")));
    }

    @Test
    void delete_callsBankDeleteAccount() throws Exception {
        script("1234567890\n");

        flows.delete();

        verify(bank).deleteAccount(1234567890L);
        assertTrue(out.toString().contains("Deleted account 1234567890."));
    }

    @Test
    void delete_invalidAccount_printsErrorAndContinues() throws Exception {
        script("99\n");
        doThrow(new InvalidAccountException("Failed to find account for number: 99"))
            .when(bank).deleteAccount(99L);

        assertDoesNotThrow(flows::delete);

        assertTrue(out.toString().contains("Error: Failed to find account for number: 99"));
    }

    @Test
    void delete_accountNotEmpty_printsErrorAndContinues() throws Exception {
        script("1234567890\n");
        doThrow(new AccountNotEmptyException(
            "Account 1234567890 still has a balance of 150.00; withdraw or transfer it first."))
            .when(bank).deleteAccount(1234567890L);

        assertDoesNotThrow(flows::delete);

        assertTrue(out.toString().contains(
            "Error: Account 1234567890 still has a balance of 150.00; withdraw or transfer it first."));
    }

    @Test
    void list_printsEveryAccount() {
        AccountDTO a = new AccountDTO(1L, 7L, AccountType.CURRENT, new BigDecimal("20"), Instant.EPOCH);
        AccountDTO b = new AccountDTO(2L, 8L, AccountType.SAVINGS, new BigDecimal("30"), Instant.EPOCH);
        when(bank.listAccounts()).thenReturn(java.util.List.of(a, b));

        flows.list();

        verify(bank).listAccounts();
        assertEquals(String.join(System.lineSeparator(),
            "    Account",
            "      Account number: 1",
            "      Customer ID:    7",
            "      Type:           CURRENT",
            "      Balance:        20",
            "      Opened:         1970-01-01T00:00:00Z",
            "",
            "    Account",
            "      Account number: 2",
            "      Customer ID:    8",
            "      Type:           SAVINGS",
            "      Balance:        30",
            "      Opened:         1970-01-01T00:00:00Z") + System.lineSeparator(), out.toString());
    }

    @Test
    void list_empty_printsNoAccountsFound() {
        when(bank.listAccounts()).thenReturn(java.util.List.of());

        flows.list();

        verify(bank).listAccounts();
        assertEquals("    No accounts found." + System.lineSeparator(), out.toString());
    }
}
