package com.banking.model;

import java.math.BigDecimal;

import java.time.Instant;

import com.banking.exception.InsufficientBalanceException;

public record SavingsAccount(long accountId, long accountNumber, long customerId, BigDecimal balance, Instant createdAt)
        implements Account {

    private static final BigDecimal MIN_BALANCE = BigDecimal.valueOf(100); // Minimum balance for a savings account

    @Override
    public SavingsAccount withBalance(BigDecimal newBalance) {
        return new SavingsAccount(accountId, accountNumber, customerId, newBalance, createdAt);
    }

    @Override
    public Account withdraw(BigDecimal amount) throws InsufficientBalanceException {
        if (balance().subtract(amount).compareTo(MIN_BALANCE) < 0) {
            throw new InsufficientBalanceException(
                "Withdrawal would result in balance below minimum required balance of " + MIN_BALANCE);
        }
        return Account.super.withdraw(amount);
    }

    /** Equal if same account id (DB primary key); the type is implied by the record class. */
    @Override
    public boolean equals(Object o) {
        return o instanceof SavingsAccount other && accountId == other.accountId;
    }

    @Override
    public int hashCode() {
        return Long.hashCode(accountId);
    }
}
