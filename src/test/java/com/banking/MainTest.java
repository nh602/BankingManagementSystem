package com.banking;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.Scanner;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.banking.cli.ConsoleInput;
import com.banking.cli.MainMenu;
import com.banking.dto.CreateCustomerRequest;
import com.banking.dto.CustomerDTO;
import com.banking.service.BankService;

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
        ConsoleInput.setScanner(new Scanner(System.in));
    }

    @Test
    void run_exitChosen_returnsNormally() {
        ConsoleInput.setScanner(new Scanner("4\n"));

        assertDoesNotThrow(() -> Main.run(MainMenu.create(bank)));

        verifyNoInteractions(bank);
    }

    @Test
    void run_standardInputEnds_exitsCleanlyWithGoodbye() {
        ConsoleInput.setScanner(new Scanner(""));

        assertDoesNotThrow(() -> Main.run(MainMenu.create(bank)));

        assertTrue(out.toString().contains("Input closed. Goodbye."));
        verifyNoInteractions(bank);
    }

    @Test
    void run_doingOneOperationThenExit_returnsNormally() {
        ConsoleInput.setScanner(new Scanner("3\n1\nAda\n\n\n4\n"));
        CreateCustomerRequest request = new CreateCustomerRequest("Ada", null, null);
        when(bank.createCustomer(request)).thenReturn(new CustomerDTO(5L, "Ada", null, null));

        assertDoesNotThrow(() -> Main.run(MainMenu.create(bank)));

        verify(bank).createCustomer(request);
        verifyNoMoreInteractions(bank);
    }
}
