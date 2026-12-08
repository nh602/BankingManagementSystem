package com.banking.exception;

/** Thrown when an operation refers to a customer id that does not exist. */
public class InvalidCustomerException extends IllegalStateException {
    public InvalidCustomerException(String message) {
        super(message);
    }

    public InvalidCustomerException(String message, Throwable cause) {
        super(message, cause);
    }

    public static InvalidCustomerException noSuchCustomer(long customerId) {
        return new InvalidCustomerException("No customer exists with id %d.".formatted(customerId));
    }

    public static InvalidCustomerException noSuchCustomer(long customerId, Throwable cause) {
        return new InvalidCustomerException("No customer exists with id %d.".formatted(customerId), cause);
    }
}
