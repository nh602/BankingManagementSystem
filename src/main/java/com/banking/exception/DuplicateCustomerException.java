package com.banking.exception;

/** Thrown when a customer cannot be created because a unique value (the email) is already in use. */
public class DuplicateCustomerException extends IllegalStateException {
    public DuplicateCustomerException(String message, Throwable cause) {
        super(message, cause);
    }
}
