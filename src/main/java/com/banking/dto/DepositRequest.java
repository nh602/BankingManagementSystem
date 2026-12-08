package com.banking.dto;

import java.math.BigDecimal;

/** Input for depositing funds. */
public record DepositRequest(long accountNumber, BigDecimal amount) {
    public DepositRequest {
        AmountRules.requirePositive(amount);
    }
}
