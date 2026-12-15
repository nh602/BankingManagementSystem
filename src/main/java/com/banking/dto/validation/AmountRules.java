package com.banking.dto.validation;

import java.math.BigDecimal;

/** Money validation shared by request DTOs. */
public final class AmountRules {

    private AmountRules() {
    }

    public static void requirePositive(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero.");
        }
        requireMoneyFormat(amount);
    }

    public static void requireMoneyFormat(BigDecimal amount) {
        BigDecimal normalized = amount.stripTrailingZeros();
        if (normalized.scale() > 2) {
            throw new IllegalArgumentException("Amount can have at most 2 decimal places.");
        }
        if (normalized.precision() - normalized.scale() > 13) {
            throw new IllegalArgumentException("Amount is too large.");
        }
    }
}
