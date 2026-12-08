package com.banking.model;

import java.math.BigDecimal;

import java.time.Instant;

public record CurrentAccount(long accountId, long accountNumber, long customerId, BigDecimal balance, Instant createdAt)
        implements Account {

    @Override
    public AccountType accountType() {
        return AccountType.CURRENT;
    }

    @Override
    public CurrentAccount withBalance(BigDecimal newBalance) {
        return new CurrentAccount(accountId, accountNumber, customerId, newBalance, createdAt);
    }

    /** Equal if same account id (DB primary key); the type is implied by the record class. */
    @Override
    public boolean equals(Object o) {
        return o instanceof CurrentAccount other && accountId == other.accountId;
    }

    @Override
    public int hashCode() {
        return Long.hashCode(accountId);
    }
}
