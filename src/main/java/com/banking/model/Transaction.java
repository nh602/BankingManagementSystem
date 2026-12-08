package com.banking.model;

import java.math.BigDecimal;

/**
 * @param transactionId        internal auto-increment key
 * @param accountId            internal id of the account this row belongs to
 * @param transactionReference app-generated random reference; both legs of a transfer share it
 */
public record Transaction(long transactionId, long accountId, TransactionType transactionType, BigDecimal amount, long transactionReference) {
    public enum TransactionType {
        DEPOSIT,
        WITHDRAW,
        TRANSFER_OUT,
        TRANSFER_IN
    }
}
