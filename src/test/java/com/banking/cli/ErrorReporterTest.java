package com.banking.cli;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.banking.exception.DataAccessException;
import com.banking.exception.InsufficientBalanceException;
import com.banking.exception.InvalidAccountException;

class ErrorReporterTest {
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
            new DataAccessException("Database failure")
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
            assertEquals("Error: " + failure.getMessage() + System.lineSeparator(), out.toString());
        }
    }

    @Test
    void run_unexpectedRuntimeException_propagates() {
        NullPointerException failure = new NullPointerException("Unexpected failure");

        assertSame(failure, assertThrows(NullPointerException.class,
            () -> ErrorReporter.run(() -> { throw failure; })));
        assertEquals("", out.toString());
    }

    @Test
    void run_nullMessage_usesClassName() {
        ErrorReporter.run(() -> { throw new IllegalStateException(); });

        assertEquals("Error: IllegalStateException" + System.lineSeparator(), out.toString());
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
