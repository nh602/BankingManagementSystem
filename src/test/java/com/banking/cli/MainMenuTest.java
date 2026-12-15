package com.banking.cli;

import com.banking.dto.request.CreateAccountRequest;
import com.banking.dto.request.CreateCustomerRequest;
import com.banking.dto.request.DepositRequest;
import com.banking.dto.request.TransferRequest;
import com.banking.dto.request.UpdateAccountBalanceRequest;
import com.banking.dto.request.UpdateCustomerRequest;
import com.banking.dto.request.WithdrawRequest;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.util.Scanner;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.banking.model.Account.AccountType;
import com.banking.service.BankService;

@ExtendWith(MockitoExtension.class)
class MainMenuTest {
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
        ConsoleInput.setScanner(new Scanner(System.in));
    }

    private boolean runMenu(String input) {
        ConsoleInput.setScanner(new Scanner(input));
        Menu menu = MainMenu.create(bank);
        return menu.runOnce();
    }

    @Test
    void runOnce_createAccount_callsMatchingFlow() {
        assertTrue(runMenu("1\n1\n7\n1\n150.00\n"));
        verify(bank).createAccount(new CreateAccountRequest(7L, AccountType.SAVINGS, new BigDecimal("150.00")));
        verifyNoMoreInteractions(bank);
    }

    @Test
    void runOnce_updateAccount_callsMatchingFlow() throws Exception {
        assertTrue(runMenu("1\n2\n1234567890\n500.00\n"));
        verify(bank).updateAccount(new UpdateAccountBalanceRequest(1234567890L, new BigDecimal("500.00")));
        verifyNoMoreInteractions(bank);
    }

    @Test
    void runOnce_readAccount_callsMatchingFlow() throws Exception {
        assertTrue(runMenu("1\n3\n1234567890\n"));
        verify(bank).getAccountDetails(1234567890L);
        verifyNoMoreInteractions(bank);
    }

    @Test
    void runOnce_deleteAccount_callsMatchingFlow() throws Exception {
        assertTrue(runMenu("1\n4\n1234567890\n"));
        verify(bank).deleteAccount(1234567890L);
        verifyNoMoreInteractions(bank);
    }

    @Test
    void runOnce_transferFunds_callsMatchingFlow() throws Exception {
        assertTrue(runMenu("2\n1\n111\n222\n5.00\n"));
        verify(bank).transfer(new TransferRequest(111L, 222L, new BigDecimal("5.00")));
        verifyNoMoreInteractions(bank);
    }

    @Test
    void runOnce_withdrawFunds_callsMatchingFlow() throws Exception {
        assertTrue(runMenu("2\n2\n1234567890\n25.00\n"));
        verify(bank).withdraw(new WithdrawRequest(1234567890L, new BigDecimal("25.00")));
        verifyNoMoreInteractions(bank);
    }

    @Test
    void runOnce_depositFunds_callsMatchingFlow() throws Exception {
        assertTrue(runMenu("2\n3\n1234567890\n25.00\n"));
        verify(bank).deposit(new DepositRequest(1234567890L, new BigDecimal("25.00")));
        verifyNoMoreInteractions(bank);
    }

    @Test
    void runOnce_listTransactions_callsMatchingFlow() throws Exception {
        assertTrue(runMenu("2\n4\n1234567890\n"));
        verify(bank).listTransactions(1234567890L);
        verifyNoMoreInteractions(bank);
    }

    @Test
    void runOnce_listAllTransactions_callsMatchingFlow() {
        assertTrue(runMenu("2\n5\n"));
        verify(bank).listAllTransactions();
        verifyNoMoreInteractions(bank);
    }

    @Test
    void runOnce_createCustomerEndToEnd_callsMatchingFlow() {
        assertTrue(runMenu("3\n1\nAda\nada@x.com\n555\n"));
        verify(bank).createCustomer(new CreateCustomerRequest("Ada", "ada@x.com", "555"));
        verifyNoMoreInteractions(bank);
    }

    @Test
    void runOnce_updateCustomer_callsMatchingFlow() {
        assertTrue(runMenu("3\n2\n5\nAda L\nada@x.com\n555\n"));
        verify(bank).updateCustomer(new UpdateCustomerRequest(5L, "Ada L", "ada@x.com", "555"));
        verifyNoMoreInteractions(bank);
    }

    @Test
    void runOnce_readCustomer_callsMatchingFlow() {
        assertTrue(runMenu("3\n3\n5\n"));
        verify(bank).getCustomerDetails(5L);
        verifyNoMoreInteractions(bank);
    }

    @Test
    void runOnce_deleteCustomer_callsMatchingFlow() {
        assertTrue(runMenu("3\n4\n5\n"));
        verify(bank).deleteCustomer(5L);
        verifyNoMoreInteractions(bank);
    }

    @Test
    void runOnce_listCustomers_callsMatchingFlow() {
        assertTrue(runMenu("3\n5\n"));
        verify(bank).listCustomers();
        verifyNoMoreInteractions(bank);
    }

    @Test
    void runOnce_listAccounts_callsMatchingFlow() {
        assertTrue(runMenu("1\n5\n"));
        verify(bank).listAccounts();
        verifyNoMoreInteractions(bank);
    }

    @Test
    void runOnce_goBack_returnsToTopMenu() {
        assertTrue(runMenu("1\n6\n"));
        verifyNoInteractions(bank);
    }

    @Test
    void runOnce_fundsGoBack_returnsToTopMenu() {
        assertTrue(runMenu("2\n6\n"));
        verifyNoInteractions(bank);
    }

    @Test
    void runOnce_customerGoBack_returnsToTopMenu() {
        assertTrue(runMenu("3\n6\n"));
        verifyNoInteractions(bank);
    }

    @Test
    void runOnce_exitChoice_returnsFalse() {
        assertFalse(runMenu("4\n"));
        verifyNoInteractions(bank);
    }

    @Test
    void runOnce_invalidChoices_areRepromptedWithMessage() {
        assertFalse(runMenu("9\n4\n"));
        assertTrue(out.toString().contains("Error: expected 1-4"));
        verifyNoInteractions(bank);
    }
}
