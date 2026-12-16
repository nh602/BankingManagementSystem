package com.banking.cli;

import java.util.NoSuchElementException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.banking.exception.DataAccessException;
import com.banking.exception.InsufficientBalanceException;
import com.banking.exception.InvalidAccountException;

public final class ErrorReporter {
    private static final Logger logger = LoggerFactory.getLogger(ErrorReporter.class);

    private ErrorReporter() {}


    /*
     * A functional interface for a banking action that may throw specific exceptions.
     * Allows files in flow/ to pass a lambda to ErrorReporter.run() to handle exceptions in a consistent way.
     */
    @FunctionalInterface
    public interface BankAction {
        void run() throws InvalidAccountException, InsufficientBalanceException;
    }

    /** Runs the action, reporting friendly failures and logging unexpected details. */
    public static void run(BankAction action) {
        try {
            action.run();
        } catch (NoSuchElementException e) {
            throw e;
        } catch (DataAccessException e) {
            logger.error("Database action failed", e);
            ConsoleOutput.println("Error: The database is currently unavailable or the request could not be completed. "
                + "Please try again later.");
        } catch (InvalidAccountException | InsufficientBalanceException | IllegalArgumentException
                | IllegalStateException e) {
            String message = describe(e);
            ConsoleOutput.println("Error: " + (message == null ? e.getClass().getSimpleName() : message));
        } catch (RuntimeException e) {
            logger.error("Unexpected error while running banking action", e);
            ConsoleOutput.println("Error: An unexpected error occurred. Please try again.");
        }
    }

    /** Message for the user: the exception's message plus the underlying cause, if it adds anything. */
    public static String describe(Throwable e) {
        Throwable root = e;
        while (root.getCause() != null) {
            root = root.getCause();
        }
        String message = e.getMessage();
        if (root != e && root.getMessage() != null && (message == null || !message.contains(root.getMessage()))) {
            return message + " (cause: " + root.getMessage() + ")";
        }
        return message;
    }

}
