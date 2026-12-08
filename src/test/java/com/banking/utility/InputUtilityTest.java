package com.banking.utility;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.util.NoSuchElementException;
import java.util.Scanner;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.banking.model.Account.AccountType;

class InputUtilityTest {

    private final PrintStream originalOut = System.out;
    private ByteArrayOutputStream out;

    @BeforeEach
    void capture() {
        out = new ByteArrayOutputStream();
        System.setOut(new PrintStream(out));
    }

    @AfterEach
    void restore() {
        System.setOut(originalOut);
        InputUtility.setScanner(new Scanner(System.in));
    }

    private static void script(String input) {
        InputUtility.setScanner(new Scanner(input));
    }

    @Test
    void getInput_printsPromptAndReturnsLine() {
        script("hello world\n");

        assertEquals("hello world", InputUtility.getInput("Say: "));
        assertTrue(out.toString().startsWith("Say: "));
    }

    @Test
    void getInput_endOfInput_throwsNoSuchElement() {
        script("");

        assertThrows(NoSuchElementException.class, () -> InputUtility.getInput("? "));
    }

    @Test
    void getInput_lengthBounded_repromptsUntilWithinBounds() {
        script("a\ntoolongvalue\nokay\n");

        assertEquals("okay", InputUtility.getInput("? ", 2, 5));
        assertTrue(out.toString().contains("Input must be between 2 and 5 characters long."));
    }

    @Test
    void getInput_lengthBounded_boundsAreInclusive() {
        script("ab\n");
        assertEquals("ab", InputUtility.getInput("? ", 2, 5));

        script("abcde\n");
        assertEquals("abcde", InputUtility.getInput("? ", 2, 5));
    }

    @Test
    void getIntInput_repromptsOnNonNumeric() {
        script("abc\n4.5\n42\n");

        assertEquals(42, InputUtility.getIntInput("? "));
        assertTrue(out.toString().contains("Invalid input. Please enter a valid integer."));
    }

    @Test
    void getLongInput_trimsWhitespaceAndParsesLargeValues() {
        script("  1234567890123  \n");

        assertEquals(1_234_567_890_123L, InputUtility.getLongInput("? "));
    }

    @Test
    void getLongInput_repromptsOnInvalid() {
        script("12x\n\n7\n");

        assertEquals(7L, InputUtility.getLongInput("? "));
    }

    @Test
    void getMoneyInput_parsesDecimalPreservingScale() {
        script(" 10.50 \n");

        assertEquals(new BigDecimal("10.50"), InputUtility.getMoneyInput("? "));
    }

    @Test
    void getMoneyInput_repromptsOnInvalid() {
        script("ten\n$5\n5\n");

        assertEquals(new BigDecimal("5"), InputUtility.getMoneyInput("? "));
    }

    @Test
    void getNonNegativeMoneyInput_acceptsZeroRejectsNegative() {
        script("-1\n0\n");

        assertEquals(0, BigDecimal.ZERO.compareTo(InputUtility.getNonNegativeMoneyInput("? ")));
        assertTrue(out.toString().contains("Amount cannot be negative."));
    }

    @Test
    void getPositiveMoneyInput_rejectsZeroAndNegative() {
        script("0\n-3\n3.25\n");

        assertEquals(new BigDecimal("3.25"), InputUtility.getPositiveMoneyInput("? "));
        assertEquals(2, out.toString().split("Amount must be greater than zero.", -1).length - 1);
    }

    @Test
    void getEnumInput_showsNumberedMenuAndReturnsChoice() {
        script("2\n");

        assertEquals(AccountType.CURRENT, InputUtility.getEnumInput("? ", AccountType.class));
        assertTrue(out.toString().contains("1. SAVINGS"));
        assertTrue(out.toString().contains("2. CURRENT"));
    }

    @Test
    void getEnumInput_outOfRangeOrNonNumeric_reprompts() {
        script("0\n3\nx\n1\n");

        assertEquals(AccountType.SAVINGS, InputUtility.getEnumInput("? ", AccountType.class));
        assertTrue(out.toString().contains("Error: expected 1-2"));
    }
}
