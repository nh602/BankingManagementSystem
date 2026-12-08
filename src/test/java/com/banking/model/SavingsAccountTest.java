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
    void accountType_savings_isSavings() {
        assertEquals(Account.AccountType.SAVINGS, account("150.00").accountType());
    }

    @Test
    void minimumBalance_savings_is100() {
        assertEquals(BigDecimal.valueOf(100), account("150.00").minimumBalance());
    }

    @Test
    void withdraw_belowMinimum_messageNamesMinimum() {
        InsufficientBalanceException exception = assertThrows(InsufficientBalanceException.class,
            () -> account("150.00").withdraw(new BigDecimal("50.01")));

        assertEquals("Withdrawal would result in balance below minimum required balance of 100",
            exception.getMessage());
    }

    @Test
    void overrideBalance_savingsBelow100Rejected_exactly100Allowed() {
        SavingsAccount original = account("150.00");
        for (BigDecimal invalid : new BigDecimal[] {new BigDecimal("99.99"), null}) {
            IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> original.overrideBalance(invalid));
            assertEquals("Balance must be at least 100 for a SAVINGS account.", exception.getMessage());
        }

        assertEquals(BigDecimal.valueOf(100), original.overrideBalance(BigDecimal.valueOf(100)).balance());
        assertEquals(new BigDecimal("150.00"), original.balance());
    }

    @Test
    void deposit_whileBelowMinimum_isAllowed() {
        SavingsAccount original = account("60");
        Account result = original.deposit(BigDecimal.TEN);

        assertEquals(new BigDecimal("70"), result.balance());
        assertEquals(new BigDecimal("60"), original.balance());
    }

    @Test
    void withdraw_whenBelowMinimum_checksPositiveAmountFirst() {
        SavingsAccount original = account("60.00");
        for (BigDecimal invalid : new BigDecimal[] {BigDecimal.ZERO, new BigDecimal("-10")}) {
            IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> original.withdraw(invalid));
            assertEquals("Withdrawal amount must be positive.", exception.getMessage());
        }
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
