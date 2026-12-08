package com.banking.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.Instant;

import org.junit.jupiter.api.Test;

import com.banking.exception.InsufficientBalanceException;
import com.banking.model.Account.AccountType;

/** Tests Account's shared default logic (via CurrentAccount, which does not override it). */
class AccountTest {

    private static final Instant CREATED = Instant.parse("2026-01-01T00:00:00Z");

    private static Account current(long id, String balance) {
        return new CurrentAccount(id, 1_000_000_000L + id, 7L, new BigDecimal(balance), CREATED);
    }

    @Test
    void accountType_enumMinimums() {
        assertEquals(BigDecimal.valueOf(100), AccountType.SAVINGS.minimumBalance());
        assertEquals(BigDecimal.ZERO, AccountType.CURRENT.minimumBalance());
    }

    @Test
    void deposit_positiveAmount_returnsNewAccountWithIncreasedBalance() {
        Account original = current(1, "50.00");

        Account result = original.deposit(new BigDecimal("25.50"));

        assertEquals(0, new BigDecimal("75.50").compareTo(result.balance()));
        assertEquals(new BigDecimal("50.00"), original.balance(), "accounts are immutable");
    }

    @Test
    void deposit_zeroOrNegative_throwsIllegalArgument() {
        Account a = current(1, "50.00");

        assertThrows(IllegalArgumentException.class, () -> a.deposit(BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class, () -> a.deposit(new BigDecimal("-1")));
    }

    @Test
    void withdraw_validAmount_returnsNewAccountWithDecreasedBalance() throws InsufficientBalanceException {
        Account result = current(1, "50.00").withdraw(new BigDecimal("20.00"));

        assertEquals(0, new BigDecimal("30.00").compareTo(result.balance()));
    }

    @Test
    void withdraw_moreThanBalance_throwsInsufficientBalance() {
        Account a = current(1, "50.00");

        assertThrows(InsufficientBalanceException.class, () -> a.withdraw(new BigDecimal("50.01")));
    }

    @Test
    void withdraw_zeroOrNegative_throwsIllegalArgument() {
        Account a = current(1, "50.00");

        assertThrows(IllegalArgumentException.class, () -> a.withdraw(BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class, () -> a.withdraw(new BigDecimal("-5")));
    }

    @Test
    void withBalance_keepsConcreteTypeAndOtherFields() {
        Account a = current(1, "50.00").withBalance(new BigDecimal("9"));

        assertInstanceOf(CurrentAccount.class, a);
        assertEquals(1L, a.accountId());
        assertEquals(7L, a.customerId());
        assertEquals(CREATED, a.createdAt());
    }

    @Test
    void of_buildsMatchingSubtype() {
        assertInstanceOf(SavingsAccount.class,
            Account.of(AccountType.SAVINGS, 1, 1_000_000_001L, 7, BigDecimal.TEN, CREATED));
        assertInstanceOf(CurrentAccount.class,
            Account.of(AccountType.CURRENT, 1, 1_000_000_001L, 7, BigDecimal.TEN, CREATED));
    }

    @Test
    void equals_sameAccountId_areEqualEvenIfBalanceDiffers() {
        assertEquals(current(1, "50.00"), current(1, "99.00"));
    }

    @Test
    void equals_differentAccountId_notEqual() {
        assertNotEquals(current(1, "50.00"), current(2, "50.00"));
    }

    @Test
    void equals_sameIdDifferentType_notEqual() {
        Account savings = new SavingsAccount(1, 1_000_000_001L, 7L, new BigDecimal("50.00"), CREATED);

        assertNotEquals(current(1, "50.00"), savings);
        assertNotEquals(savings, current(1, "50.00"));
    }

    @Test
    void hashCode_equalAccounts_haveSameHashCode() {
        assertEquals(current(1, "50.00").hashCode(), current(1, "99.00").hashCode());
    }
}
