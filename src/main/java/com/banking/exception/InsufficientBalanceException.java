package com.banking.exception;

/**
 * Checked exception: a withdrawal or transfer would take an account below its type's minimum
 * balance (0 for current accounts, 100 for savings). Thrown by {@code Account.withdraw}; the
 * message is safe to show to the user.
 */
public class InsufficientBalanceException extends Exception {
    public InsufficientBalanceException(String message) {
        super(message);
    }
}
