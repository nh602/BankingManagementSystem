package com.banking.dto.request;

import com.banking.dto.validation.AmountRules;

import java.math.BigDecimal;

/** Input for transferring funds between accounts. */
public record TransferRequest(long fromAccountNumber, long toAccountNumber, BigDecimal amount) {
    public TransferRequest {
        AmountRules.requirePositive(amount);
        if (fromAccountNumber == toAccountNumber) {
            throw new IllegalArgumentException("Cannot transfer to the same account.");
        }
    }
}
