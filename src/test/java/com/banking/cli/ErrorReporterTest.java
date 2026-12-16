package com.banking.cli;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.sql.SQLException;
import java.util.InputMismatchException;
import java.util.NoSuchElementException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.ThrowableProxy;
import ch.qos.logback.core.read.ListAppender;

import com.banking.exception.DataAccessException;
import com.banking.exception.InsufficientBalanceException;
import com.banking.exception.InvalidAccountException;

class ErrorReporterTest {
    private final PrintStream originalOut = System.out;
    private ByteArrayOutputStream out;
    private Logger logger;
    private ListAppender<ILoggingEvent> logs;
    private boolean originalAdditive;
    private Level originalLevel;

    @BeforeEach
    void captureOutput() {
        out = new ByteArrayOutputStream();
        System.setOut(new PrintStream(out));
        logger = (Logger) LoggerFactory.getLogger(ErrorReporter.class);
        originalAdditive = logger.isAdditive();
        originalLevel = logger.getLevel();
        logger.setAdditive(false);
        logger.setLevel(Level.ERROR);
        logs = new ListAppender<>();
        logs.start();
        logger.addAppender(logs);
    }

    @AfterEach
    void restore() {
        System.setOut(originalOut);
        logger.detachAppender(logs);
        logs.stop();
        logger.setAdditive(originalAdditive);
        logger.setLevel(originalLevel);
    }

    @Test
    void run_noFailure_printsNothing() {
        ErrorReporter.run(() -> {});

        assertEquals("", out.toString());
    }

    @Test
    void run_eachExpectedExceptionType_printsErrorPrefixAndMessage() {
        Exception[] failures = {
            new InvalidAccountException("Invalid account"),
            new InsufficientBalanceException("Insufficient balance"),
            new IllegalArgumentException("Invalid argument"),
            new IllegalStateException("Invalid state"),
            new NumberFormatException("Invalid number"),
            new java.util.concurrent.CancellationException("Action cancelled")
        };

        for (Exception failure : failures) {
            out.reset();
            assertDoesNotThrow(() -> ErrorReporter.run(() -> {
                if (failure instanceof InvalidAccountException invalid) {
                    throw invalid;
                }
                if (failure instanceof InsufficientBalanceException insufficient) {
                    throw insufficient;
                }
                throw (RuntimeException) failure;
            }));
            assertEquals("    Error: " + failure.getMessage() + System.lineSeparator(), out.toString());
        }
        assertTrue(logs.list.isEmpty());
    }

    @Test
    void run_databaseFailure_printsFriendlyMessageAndLogsFullException() {
        DataAccessException failure = new DataAccessException(
            "Create customer failed: Communications link failure",
            new SQLException("Connection refused"));

        assertDoesNotThrow(() -> ErrorReporter.run(() -> { throw failure; }));

        assertEquals("    Error: The database is currently unavailable or the request could not be completed. "
            + "Please try again later." + System.lineSeparator(), out.toString());
        assertLogged(failure);
    }

    @Test
    void run_unexpectedRuntimeExceptions_printFriendlyMessageAndLogFullException() {
        RuntimeException[] failures = {
            new NullPointerException("Unexpected internal failure"),
            new ArithmeticException("Internal arithmetic failure"),
            new RuntimeException("Internal failure", new SQLException("Private database details")),
            new RuntimeException()
        };

        for (RuntimeException failure : failures) {
            out.reset();
            logs.list.clear();
            assertDoesNotThrow(() -> ErrorReporter.run(() -> { throw failure; }));

            assertEquals("    Error: An unexpected error occurred. Please try again."
                + System.lineSeparator(), out.toString());
            assertLogged(failure);
        }
    }

    @Test
    void run_endOfInput_propagatesWithoutOutputOrLogging() {
        for (NoSuchElementException failure : new NoSuchElementException[] {
                new NoSuchElementException("End of input"), new InputMismatchException("Invalid input")}) {
            assertSame(failure, assertThrows(NoSuchElementException.class,
                () -> ErrorReporter.run(() -> { throw failure; })));
        }
        assertEquals("", out.toString());
        assertTrue(logs.list.isEmpty());
    }

    private void assertLogged(RuntimeException failure) {
        assertEquals(1, logs.list.size());
        ILoggingEvent event = logs.list.get(0);
        assertEquals(Level.ERROR, event.getLevel());
        assertSame(failure, ((ThrowableProxy) event.getThrowableProxy()).getThrowable());
    }

    @Test
    void run_nullMessage_usesClassName() {
        ErrorReporter.run(() -> { throw new IllegalStateException(); });

        assertEquals("    Error: IllegalStateException" + System.lineSeparator(), out.toString());
    }

    @Test
    void describe_noCause_returnsMessage() {
        assertEquals("boom", ErrorReporter.describe(new IllegalStateException("boom")));
    }

    @Test
    void describe_causeAddsInfo_appendsRootCause() {
        Exception e = new IllegalStateException("Create failed", new RuntimeException("Connection refused"));

        assertEquals("Create failed (cause: Connection refused)", ErrorReporter.describe(e));
    }

    @Test
    void describe_causeAlreadyInMessage_notDuplicated() {
        Exception e = new IllegalStateException("Create failed: Connection refused",
            new RuntimeException("Connection refused"));

        assertEquals("Create failed: Connection refused", ErrorReporter.describe(e));
    }

    @Test
    void describe_nullMessageAndNoCause_returnsNull() {
        assertNull(ErrorReporter.describe(new IllegalStateException()));
    }
}
