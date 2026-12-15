package com.banking.dto.request;

import com.banking.dto.validation.AmountRules;

import java.math.BigDecimal;

/** Input for withdrawing funds. */
public record WithdrawRequest(long accountNumber, BigDecimal amount) {
    public WithdrawRequest {
        AmountRules.requirePositive(amount);
    }
}
