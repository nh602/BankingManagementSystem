package com.banking.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ConsoleOutputTest {
    private final PrintStream originalOut = System.out;
    private ByteArrayOutputStream out;

    @BeforeEach
    void captureOutput() {
        out = new ByteArrayOutputStream();
        System.setOut(new PrintStream(out, true));
    }

    @AfterEach
    void restoreOutput() {
        System.setOut(originalOut);
    }

    @Test
    void println_indentsEveryLineAndLeavesBlankLinesEmpty() {
        ConsoleOutput.println("one" + System.lineSeparator() + System.lineSeparator() + "two");

        String nl = System.lineSeparator();
        assertEquals("    one" + nl + nl + "    two" + nl, out.toString());
    }

    @Test
    void printAll_separatesRecordsWithBlankLine() {
        ConsoleOutput.printAll(List.of("a", "b"));

        String nl = System.lineSeparator();
        assertEquals("    a" + nl + nl + "    b" + nl, out.toString());
    }
}
