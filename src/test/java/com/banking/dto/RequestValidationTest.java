package com.banking.dto;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.banking.model.Account.AccountType;

class RequestValidationTest {

    private static final String NAME_REQUIRED = "Customer name is required.";

    private static String repeat(int n) {
        return "a".repeat(n);
    }

    private static void assertRejected(String message, Runnable construction) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, construction::run);
        assertEquals(message, e.getMessage());
    }

    @Test
    void createCustomer_validInput_keepsFields() {
        CreateCustomerRequest r = new CreateCustomerRequest("Ada", "ada@x.com", "555");

        assertEquals("Ada", r.name());
        assertEquals("ada@x.com", r.email());
        assertEquals("555", r.phone());
    }

    @Test
    void name_nullOrBlank_rejected() {
        for (String bad : new String[] {null, "  "}) {
            assertRejected(NAME_REQUIRED, () -> new CreateCustomerRequest(bad, null, null));
            assertRejected(NAME_REQUIRED, () -> new UpdateCustomerRequest(1L, bad, null, null));
        }
    }

    @Test
    void name_boundary() {
        assertDoesNotThrow(() -> new CreateCustomerRequest(repeat(100), null, null));
        assertRejected("Customer name must be 100 characters or fewer (got 101).",
            () -> new CreateCustomerRequest(repeat(101), null, null));
        assertRejected("Customer name must be 100 characters or fewer (got 101).",
            () -> new UpdateCustomerRequest(1L, repeat(101), null, null));
    }

    @Test
    void phone_boundary() {
        assertDoesNotThrow(() -> new CreateCustomerRequest("Ada", null, repeat(20)));
        assertDoesNotThrow(() -> new CreateCustomerRequest("Ada", null, null));
        assertRejected("Phone must be 20 characters or fewer (got 21).",
            () -> new CreateCustomerRequest("Ada", null, repeat(21)));
    }

    @Test
    void email_optional() {
        for (String ok : new String[] {null, "", "   "}) {
            assertDoesNotThrow(() -> new CreateCustomerRequest("Ada", ok, null));
        }
    }

    @Test
    void email_invalid() {
        assertRejected("'not-an-email' is not a valid email address (max 100 characters).",
            () -> new CreateCustomerRequest("Ada", "not-an-email", null));

        String email101 = repeat(101 - "@x.com".length()) + "@x.com";
        assertEquals(101, email101.length());
        assertRejected("'%s' is not a valid email address (max 100 characters).".formatted(email101),
            () -> new UpdateCustomerRequest(1L, "Ada", email101, null));
        assertDoesNotThrow(() -> new CreateCustomerRequest("Ada", repeat(100 - "@x.com".length()) + "@x.com", null));
    }

    @Test
    void createAccount_nullType_rejected() {
        assertRejected("Account type is required.",
            () -> new CreateAccountRequest(7L, null, BigDecimal.TEN));
    }

    @Test
    void createAccount_deposit() {
        assertDoesNotThrow(() -> new CreateAccountRequest(7L, AccountType.SAVINGS, BigDecimal.ZERO));
        assertRejected("Initial deposit must be zero or more.",
            () -> new CreateAccountRequest(7L, AccountType.SAVINGS, new BigDecimal("-0.01")));
        assertRejected("Initial deposit must be zero or more.",
            () -> new CreateAccountRequest(7L, AccountType.SAVINGS, null));
    }
}
