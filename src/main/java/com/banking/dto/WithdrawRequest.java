package com.banking.dto;

import java.math.BigDecimal;

/** Input for withdrawing funds. */
public record WithdrawRequest(long accountNumber, BigDecimal amount) {
    public WithdrawRequest {
        AmountRules.requirePositive(amount);
    }
}
