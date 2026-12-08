package com.banking.repository;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

class NumberGeneratorTest {

    private static final long MIN = 1_000_000_000L;
    private static final long MAX = 9_999_999_999L;

    @Test
    void generate_returnsTenDigitNumber() {
        for (int i = 0; i < 10_000; i++) {
            long n = NumberGenerator.generate();
            assertTrue(n >= MIN && n <= MAX, "out of range: " + n);
        }
    }

    @Test
    void generate_manyCalls_areEffectivelyUnique() {
        Set<Long> seen = new HashSet<>();
        for (int i = 0; i < 1_000; i++) {
            seen.add(NumberGenerator.generate());
        }
        // 1000 draws from 9e9 values: a collision is astronomically unlikely, allow a tiny margin.
        assertTrue(seen.size() >= 999, "too many duplicates: " + seen.size());
    }
}
