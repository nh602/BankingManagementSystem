package com.banking.exception;

/** Thrown when an operation refers to a customer id that does not exist. */
public class InvalidCustomerException extends IllegalStateException {
    public InvalidCustomerException(String message, Throwable cause) {
        super(message, cause);
    }
}
