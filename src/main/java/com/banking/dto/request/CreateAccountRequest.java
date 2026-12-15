package com.banking.dto.request;

import com.banking.dto.validation.AmountRules;

import java.math.BigDecimal;

import com.banking.model.Account;

/** Input for opening an account. */
public record CreateAccountRequest(long customerId, Account.AccountType accountType, BigDecimal initialDeposit) {
    public CreateAccountRequest {
        if (accountType == null) {
            throw new IllegalArgumentException("Account type is required.");
        }
        if (initialDeposit == null || initialDeposit.signum() < 0) {
            throw new IllegalArgumentException("Initial deposit must be zero or more.");
        }
        AmountRules.requireMoneyFormat(initialDeposit);
    }
}
