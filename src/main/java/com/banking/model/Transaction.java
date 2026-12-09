package com.banking.model;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * @param transactionId        internal auto-increment key
 * @param accountId            internal id of the account this row belongs to
 * @param transactionReference app-generated random reference; both legs of a transfer share it
 * @param createdAt            when the entry was recorded
 */
public record Transaction(long transactionId, long accountId, TransactionType transactionType, BigDecimal amount, long transactionReference, Instant createdAt) {
    public enum TransactionType {
        DEPOSIT,
        WITHDRAW,
        TRANSFER_OUT,
        TRANSFER_IN,
        OPENING_DEPOSIT,
        ADJUSTMENT_UP,
        ADJUSTMENT_DOWN
    }
}
