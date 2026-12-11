package com.banking.exception;

/**
 * Checked exception: no account exists with the requested account number. The message is safe to
 * show to the user.
 */
public class InvalidAccountException extends Exception {
    public InvalidAccountException(String message) {
        super(message);
    }
}
