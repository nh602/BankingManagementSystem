package com.banking.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.banking.model.Transaction.TransactionType;

/** Transaction is an immutable record. */
class TransactionTest {

    private static Transaction tx(TransactionType type) {
        return new Transaction(1L, 2L, type, new BigDecimal("10.00"), 1_234_567_890L);
    }

    @Test
    void accessors_returnConstructorValues() {
        Transaction t = tx(TransactionType.DEPOSIT);

        assertEquals(1L, t.transactionId());
        assertEquals(2L, t.accountId());
        assertEquals(TransactionType.DEPOSIT, t.transactionType());
        assertEquals(new BigDecimal("10.00"), t.amount());
        assertEquals(1_234_567_890L, t.transactionReference());
    }

    @Test
    void equals_valueBased() {
        assertEquals(tx(TransactionType.WITHDRAW), tx(TransactionType.WITHDRAW));
        assertNotEquals(tx(TransactionType.WITHDRAW), tx(TransactionType.TRANSFER_OUT));
    }

    @Test
    void transactionType_matchesDatabaseEnum() {
        assertEquals(java.util.List.of("DEPOSIT", "WITHDRAW", "TRANSFER_OUT", "TRANSFER_IN"),
            java.util.Arrays.stream(TransactionType.values()).map(Enum::name).toList());
    }
}
