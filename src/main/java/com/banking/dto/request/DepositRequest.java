package com.banking.dto.request;

import com.banking.dto.validation.AmountRules;

import java.math.BigDecimal;

/** Input for depositing funds. */
public record DepositRequest(long accountNumber, BigDecimal amount) {
    public DepositRequest {
        AmountRules.requirePositive(amount);
    }
}
