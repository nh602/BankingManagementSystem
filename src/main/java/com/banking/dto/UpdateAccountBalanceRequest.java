package com.banking.dto;

import java.math.BigDecimal;

/** Input for an administrative balance override. */
public record UpdateAccountBalanceRequest(long accountNumber, BigDecimal newBalance) {
    public UpdateAccountBalanceRequest {
        if (newBalance == null || newBalance.signum() < 0) {
            throw new IllegalArgumentException("Balance must be zero or more.");
        }
        AmountRules.requireMoneyFormat(newBalance);
    }
}
