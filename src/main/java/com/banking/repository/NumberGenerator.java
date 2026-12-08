package com.banking.repository;

import java.security.SecureRandom;

/**
 * Generates random 10-digit numbers for account numbers and transaction references.
 * Uniqueness is enforced by the database.
 */
final class NumberGenerator {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final long MIN = 1_000_000_000L;
    private static final long BOUND = 9_000_000_000L;   // MIN + BOUND - 1 = 9_999_999_999

    private NumberGenerator() {
    }

    /** Returns a random number in [1_000_000_000, 9_999_999_999]. Uniqueness is enforced by the database. */
    static long generate() {
        return MIN + RANDOM.nextLong(BOUND);
    }
}
