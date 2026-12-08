package com.banking.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.Instant;

import org.junit.jupiter.api.Test;

import com.banking.exception.InsufficientBalanceException;

class CurrentAccountTest {

    private static final Instant CREATED = Instant.parse("2026-01-01T00:00:00Z");

    private static CurrentAccount account(String balance) {
        return new CurrentAccount(3L, 1_234_567_890L, 9L, new BigDecimal(balance), CREATED);
    }

    @Test
    void withdraw_entireBalance_succeeds() throws InsufficientBalanceException {
        Account result = account("40.00").withdraw(new BigDecimal("40.00"));

        assertEquals(0, BigDecimal.ZERO.compareTo(result.balance()));
    }

    @Test
    void withdraw_overBalance_throws() {
        assertThrows(InsufficientBalanceException.class,
            () -> account("40.00").withdraw(new BigDecimal("40.01")));
    }

    @Test
    void constructor_setsFields() {
        CurrentAccount a = account("40.00");

        assertEquals(3L, a.accountId());
        assertEquals(1_234_567_890L, a.accountNumber());
        assertEquals(9L, a.customerId());
        assertEquals(new BigDecimal("40.00"), a.balance());
        assertEquals(CREATED, a.createdAt());
    }
}
