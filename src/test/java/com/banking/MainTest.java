package com.banking;

import com.banking.database.connection.ConnectionProvider;
import com.banking.dto.request.CreateCustomerRequest;
import com.banking.dto.response.CustomerDTO;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Scanner;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.banking.cli.ConsoleInput;
import com.banking.cli.MainMenu;
import com.banking.cli.Menu;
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

    @Test
    void run_actionThrowsRuntimeException_returnsToMenuAndAllowsAnotherAction() {
        ConsoleInput.setScanner(new Scanner("1\n2\n3\n"));
        Runnable nextAction = mock(Runnable.class);
        Menu menu = new Menu(List.of(
                new Menu.Entry("Fail", () -> { throw new IllegalStateException("failure"); }),
                new Menu.Entry("Continue", nextAction)), "Exit");

        assertDoesNotThrow(() -> Main.run(menu));

        verify(nextAction).run();
        assertTrue(out.toString().contains("An unexpected error occurred. Please try again; "
                + "details were written to the log."));
    }

    @Test
    void run_actionThrowsLinkageErrors_returnsToMenu() {
        ConsoleInput.setScanner(new Scanner("1\n1\n2\n"));
        Runnable action = mock(Runnable.class);
        doThrow(new ExceptionInInitializerError("initialization failed"),
                new NoClassDefFoundError("initialization still failed")).when(action).run();
        Menu menu = new Menu(List.of(new Menu.Entry("Fail", action)), "Exit");

        assertDoesNotThrow(() -> Main.run(menu));

        verify(action, times(2)).run();
        assertTrue(out.toString().contains("An unexpected error occurred."));
    }

    @Test
    void checkDatabase_connectionAvailable_closesConnectionAndSucceeds() throws SQLException {
        Connection connection = mock(Connection.class);

        assertTrue(Main.checkDatabase(() -> connection));

        verify(connection).close();
    }

    @Test
    void checkDatabase_sqlException_returnsFailure() {
        assertStartupFailure(() -> { throw new SQLException("connection refused"); });
    }

    @Test
    void checkDatabase_runtimeException_returnsFailure() {
        assertStartupFailure(() -> { throw new IllegalStateException("bad configuration"); });
    }

    @Test
    void checkDatabase_initializationError_returnsFailure() {
        assertStartupFailure(() -> { throw new ExceptionInInitializerError("bad configuration"); });
    }

    @Test
    void checkDatabase_linkageError_returnsFailure() {
        assertStartupFailure(() -> { throw new NoClassDefFoundError("driver unavailable"); });
    }

    @Test
    void checkDatabase_closeFails_returnsFailure() throws SQLException {
        Connection connection = mock(Connection.class);
        doThrow(new SQLException("close failed")).when(connection).close();

        assertStartupFailure(() -> connection);

        verify(connection).close();
    }

    private void assertStartupFailure(ConnectionProvider connections) {
        assertFalse(Main.checkDatabase(connections));
        assertTrue(out.toString().contains("Unable to connect to the database. Make sure MySQL "
                + "is running and db.properties is correct. See logs/banking.log for details."));
    }
}
