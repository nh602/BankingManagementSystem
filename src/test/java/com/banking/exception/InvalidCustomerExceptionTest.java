package com.banking.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;

class InvalidCustomerExceptionTest {
    @Test
    void noSuchCustomer_hasStandardMessage() {
        assertEquals("No customer exists with id 5.",
            InvalidCustomerException.noSuchCustomer(5L).getMessage());
    }

    @Test
    void noSuchCustomer_withCause_preservesCauseAndStandardMessage() {
        Throwable cause = new IllegalStateException("database failure");

        InvalidCustomerException exception = InvalidCustomerException.noSuchCustomer(99L, cause);

        assertEquals("No customer exists with id 99.", exception.getMessage());
        assertSame(cause, exception.getCause());
    }
}
