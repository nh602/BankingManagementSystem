package com.banking.dto.response;

import java.math.BigDecimal;
import java.time.Instant;

import com.banking.model.Transaction;

/** Ledger entry as exposed by {@link com.banking.service.BankService}; internal ids are not included. */
public record TransactionDTO(Transaction.TransactionType transactionType, BigDecimal amount,
        long transactionReference, Instant createdAt) {
}
