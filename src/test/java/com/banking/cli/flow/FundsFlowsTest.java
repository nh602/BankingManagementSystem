package com.banking.cli.flow;

import com.banking.cli.ConsoleInput;
import com.banking.dto.request.DepositRequest;
import com.banking.dto.request.TransferRequest;
import com.banking.dto.request.WithdrawRequest;
import com.banking.dto.response.TransactionDTO;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verifyNoInteractions;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Scanner;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.banking.exception.InsufficientBalanceException;
import com.banking.exception.InvalidAccountException;
import com.banking.model.Transaction.TransactionType;
import com.banking.service.BankService;

@ExtendWith(MockitoExtension.class)
class FundsFlowsTest {
    @Mock BankService bank;

    private final PrintStream originalOut = System.out;
    private ByteArrayOutputStream out;
    private FundsFlows flows;

    @BeforeEach
    void captureOutput() {
        out = new ByteArrayOutputStream();
        System.setOut(new PrintStream(out));
        flows = new FundsFlows(bank);
    }

    @AfterEach
    void restore() {
        System.setOut(originalOut);
        ConsoleInput.setScanner(new Scanner(System.in));
    }

    private static void script(String input) {
        ConsoleInput.setScanner(new Scanner(input));
    }

    @Test
    void deposit_callsBankDeposit() throws Exception {
        script("1234567890\n25.00\n");

        flows.deposit();

        verify(bank).deposit(new DepositRequest(1234567890L, new BigDecimal("25.00")));
        assertTrue(out.toString().contains("Account number: Amount: "));
        assertTrue(out.toString().contains("Deposited 25.00 into account 1234567890."));
    }

    @Test
    void deposit_invalidAccount_reportsErrorAndContinues() throws Exception {
        script("99\n25.00\n");
        doThrow(new InvalidAccountException("Failed to find account for number: 99"))
            .when(bank).deposit(any());

        assertDoesNotThrow(() -> flows.deposit());

        assertTrue(out.toString().contains("Error: Failed to find account for number: 99"));
    }

    @Test
    void withdraw_callsBankWithdraw() throws Exception {
        script("1234567890\n25.00\n");

        flows.withdraw();

        verify(bank).withdraw(new WithdrawRequest(1234567890L, new BigDecimal("25.00")));
        assertTrue(out.toString().contains("Account number: Amount: "));
        assertTrue(out.toString().contains("Withdrew 25.00 from account 1234567890."));
    }

    @Test
    void withdraw_insufficientBalance_reportsErrorAndContinues() throws Exception {
        script("1234567890\n1000\n");
        doThrow(new InsufficientBalanceException("Insufficient funds for withdrawal."))
            .when(bank).withdraw(any());

        assertDoesNotThrow(() -> flows.withdraw());

        assertTrue(out.toString().contains("Error: Insufficient funds for withdrawal."));
    }

    @Test
    void transfer_callsBankTransferWithBothAccounts() throws Exception {
        script("111\n222\n5.00\n");

        flows.transfer();

        verify(bank).transfer(new TransferRequest(111L, 222L, new BigDecimal("5.00")));
        assertTrue(out.toString().contains("From account number: To account number: Amount: "));
        assertTrue(out.toString().contains("Transferred 5.00 from account 111 to account 222."));
    }

    @Test
    void transfer_insufficientBalance_reportsErrorAndContinues() throws Exception {
        script("111\n222\n5.00\n");
        doThrow(new InsufficientBalanceException("Insufficient funds for withdrawal."))
            .when(bank).transfer(any());

        assertDoesNotThrow(() -> flows.transfer());

        assertTrue(out.toString().contains("Error: Insufficient funds for withdrawal."));
    }

    @Test
    void transfer_sameAccount_printsValidationErrorAndDoesNotCallBank() {
        script("111\n111\n5.00\n");

        assertDoesNotThrow(() -> flows.transfer());

        assertTrue(out.toString().contains("Error: Cannot transfer to the same account."));
        verifyNoInteractions(bank);
    }

    @Test
    void deposit_amountReprompted_whenNotPositive() throws Exception {
        script("1\n0\n-3\n5\n");

        flows.deposit();

        verify(bank).deposit(new DepositRequest(1L, new BigDecimal("5")));
        assertTrue(out.toString().contains("Amount must be greater than zero."));
        assertTrue(out.toString().contains("Deposited 5 into account 1."));
    }

    @Test
    void listTransactions_printsOneLinePerEntry() throws Exception {
        script("1234567890\n");
        when(bank.listTransactions(1234567890L)).thenReturn(List.of(
            new TransactionDTO(TransactionType.WITHDRAW, new BigDecimal("5.00"), 22L, Instant.parse("2026-01-02T00:00:00Z")),
            new TransactionDTO(TransactionType.DEPOSIT, new BigDecimal("10.00"), 11L, Instant.parse("2026-01-01T00:00:00Z"))));

        flows.listTransactions();

        String text = out.toString();
        assertTrue(text.contains("Account number: "));
        assertTrue(text.contains("      Type:      WITHDRAW"));
        assertTrue(text.contains("      Amount:    5.00"));
        assertTrue(text.contains("      Reference: 22"));
        assertTrue(text.contains("      Date:      2026-01-02T00:00:00Z"));
        assertTrue(text.contains("      Type:      DEPOSIT"));
        assertTrue(text.indexOf("WITHDRAW") < text.indexOf("DEPOSIT"));
    }

    @Test
    void listTransactions_empty_printsNoTransactionsFound() throws Exception {
        script("1234567890\n");
        when(bank.listTransactions(1234567890L)).thenReturn(List.of());

        flows.listTransactions();

        assertTrue(out.toString().contains("No transactions found."));
    }

    @Test
    void listTransactions_invalidAccount_reportsErrorAndContinues() throws Exception {
        script("99\n");
        when(bank.listTransactions(99L)).thenThrow(new InvalidAccountException("Failed to find account for number: 99"));

        assertDoesNotThrow(() -> flows.listTransactions());

        assertTrue(out.toString().contains("Error: Failed to find account for number: 99"));
    }

    @Test
    void listAllTransactions_printsOneLinePerEntryWithoutPrompting() {
        when(bank.listAllTransactions()).thenReturn(List.of(
            new TransactionDTO(TransactionType.WITHDRAW, new BigDecimal("5.00"), 22L, Instant.parse("2026-01-02T00:00:00Z")),
            new TransactionDTO(TransactionType.DEPOSIT, new BigDecimal("10.00"), 11L, Instant.parse("2026-01-01T00:00:00Z"))));

        flows.listAllTransactions();

        String text = out.toString();
        assertTrue(text.contains("      Reference: 22"));
        assertTrue(text.contains("      Reference: 11"));
        assertTrue(!text.contains("Account number"));
    }

    @Test
    void listAllTransactions_empty_printsNoTransactionsFound() {
        when(bank.listAllTransactions()).thenReturn(List.of());

        flows.listAllTransactions();

        assertTrue(out.toString().contains("No transactions found."));
    }
}
