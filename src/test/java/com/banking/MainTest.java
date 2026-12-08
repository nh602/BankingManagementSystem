package com.banking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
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
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.banking.dto.AccountDTO;
import com.banking.dto.CreateAccountRequest;
import com.banking.dto.CreateCustomerRequest;
import com.banking.dto.CustomerDTO;
import com.banking.model.Account.AccountType;
import com.banking.utility.InputUtility;

/**
 * Tests the REPL/dispatch logic in Main against a mocked BankOperations.
 * Needs Main to accept a BankOperations (instead of the static `bo` field set to null)
 * and InputUtility to be able to read scripted input.
 */
@ExtendWith(MockitoExtension.class)
class MainTest {

    @Mock BankOperations bank;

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

    @Test @Disabled("TODO")
    void replHelper_menuChoices_mapToExpectedBankOp() { }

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

    @Test @Disabled("TODO")
    void deposit_callsBankDeposit() { }

    @Test @Disabled("TODO")
    void withdraw_insufficientBalance_reportsErrorAndContinues() { }

    @Test @Disabled("TODO")
    void getAccount_invalidAccount_reportsErrorAndContinues() { }

    @Test @Disabled("TODO")
    void transfer_callsBankTransferWithBothAccounts() { }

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
}
