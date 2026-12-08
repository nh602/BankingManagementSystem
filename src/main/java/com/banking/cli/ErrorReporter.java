package com.banking.cli;

import com.banking.exception.DataAccessException;
import com.banking.exception.InsufficientBalanceException;
import com.banking.exception.InvalidAccountException;

public final class ErrorReporter {
    private ErrorReporter() {}

    @FunctionalInterface
    public interface BankAction {
        void run() throws InvalidAccountException, InsufficientBalanceException;
    }

    /** Runs the action and reports expected failures to the user. */
    public static void run(BankAction action) {
        try {
            action.run();
        } catch (InvalidAccountException | InsufficientBalanceException | IllegalArgumentException
                | IllegalStateException | DataAccessException e) {
            String message = describe(e);
            System.out.println("Error: " + (message == null ? e.getClass().getSimpleName() : message));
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
