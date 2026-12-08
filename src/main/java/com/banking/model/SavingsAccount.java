package com.banking.model;

import java.math.BigDecimal;

import java.time.Instant;

public record SavingsAccount(long accountId, long accountNumber, long customerId, BigDecimal balance, Instant createdAt)
        implements Account {

    @Override
    public AccountType accountType() {
        return AccountType.SAVINGS;
    }

    @Override
    public SavingsAccount withBalance(BigDecimal newBalance) {
        return new SavingsAccount(accountId, accountNumber, customerId, newBalance, createdAt);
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
