package com.banking.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.math.BigDecimal;
import java.time.Instant;

import org.junit.jupiter.api.Test;

import com.banking.model.Transaction.TransactionType;

/** Transaction is an immutable record. */
class TransactionTest {

    private static final Instant CREATED = Instant.parse("2026-01-01T00:00:00Z");

    private static Transaction tx(TransactionType type) {
        return new Transaction(1L, 2L, type, new BigDecimal("10.00"), 1_234_567_890L, CREATED);
    }

    @Test
    void accessors_returnConstructorValues() {
        Transaction t = tx(TransactionType.DEPOSIT);

        assertEquals(1L, t.transactionId());
        assertEquals(2L, t.accountId());
        assertEquals(TransactionType.DEPOSIT, t.transactionType());
        assertEquals(new BigDecimal("10.00"), t.amount());
        assertEquals(1_234_567_890L, t.transactionReference());
        assertEquals(CREATED, t.createdAt());
    }

    @Test
    void equals_valueBased() {
        assertEquals(tx(TransactionType.WITHDRAW), tx(TransactionType.WITHDRAW));
        assertNotEquals(tx(TransactionType.WITHDRAW), tx(TransactionType.TRANSFER_OUT));
    }

    @Test
    void transactionType_matchesDatabaseEnum() {
        assertEquals(java.util.List.of("DEPOSIT", "WITHDRAW", "TRANSFER_OUT", "TRANSFER_IN",
                "OPENING_DEPOSIT", "ADJUSTMENT_UP", "ADJUSTMENT_DOWN"),
            java.util.Arrays.stream(TransactionType.values()).map(Enum::name).toList());
    }

    @Test
    void openingDeposit_preservesTransactionType() {
        assertEquals(TransactionType.OPENING_DEPOSIT, tx(TransactionType.OPENING_DEPOSIT).transactionType());
    }

    @Test
    void adjustmentUp_preservesTransactionType() {
        assertEquals(TransactionType.ADJUSTMENT_UP, tx(TransactionType.ADJUSTMENT_UP).transactionType());
    }

    @Test
    void adjustmentDown_preservesTransactionType() {
        assertEquals(TransactionType.ADJUSTMENT_DOWN, tx(TransactionType.ADJUSTMENT_DOWN).transactionType());
    }
}
