package com.banking.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.Instant;

import org.junit.jupiter.api.Test;

import com.banking.exception.InsufficientBalanceException;

/** SavingsAccount requires a minimum balance of 100 after any withdrawal. */
class SavingsAccountTest {

    private static final Instant CREATED = Instant.parse("2026-01-01T00:00:00Z");

    private static SavingsAccount account(String balance) {
        return new SavingsAccount(1L, 1_234_567_890L, 7L, new BigDecimal(balance), CREATED);
    }

    @Test
    void withdraw_leavingExactlyMinBalance_succeeds() throws InsufficientBalanceException {
        Account result = account("150.00").withdraw(new BigDecimal("50.00"));

        assertEquals(0, new BigDecimal("100").compareTo(result.balance()));
    }

    @Test
    void withdraw_dropBelowMinBalance_throwsInsufficientBalance() {
        assertThrows(InsufficientBalanceException.class,
            () -> account("150.00").withdraw(new BigDecimal("50.01")));
    }

    @Test
    void withdraw_entireBalance_throwsBecauseOfMinimum() {
        assertThrows(InsufficientBalanceException.class,
            () -> account("150.00").withdraw(new BigDecimal("150.00")));
    }

    @Test
    void withdraw_whenAlreadyBelowMinimum_cannotWithdrawAnything() {
        assertThrows(InsufficientBalanceException.class,
            () -> account("60.00").withdraw(new BigDecimal("0.01")));
    }

    @Test
    void withdraw_zeroOrNegativeAmount_throwsIllegalArgument() {
        SavingsAccount a = account("500.00");

        assertThrows(IllegalArgumentException.class, () -> a.withdraw(BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class, () -> a.withdraw(new BigDecimal("-10")));
    }

    @Test
    void withBalance_returnsSavingsAccount() {
        SavingsAccount a = account("150.00").withBalance(new BigDecimal("1"));

        assertEquals(new BigDecimal("1"), a.balance());
        assertEquals(1L, a.accountId());
    }
}
