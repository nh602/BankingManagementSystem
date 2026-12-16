package com.banking.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MenuTest {
    private final PrintStream originalOut = System.out;
    private ByteArrayOutputStream out;

    @BeforeEach
    void captureOutput() {
        out = new ByteArrayOutputStream();
        System.setOut(new PrintStream(out));
    }

    @AfterEach
    void restore() {
        System.setOut(originalOut);
        ConsoleInput.setScanner(new Scanner(System.in));
    }

    private static void script(String input) {
        ConsoleInput.setScanner(new Scanner(input));
    }

    @Test
    void runOnce_validChoice_runsThatEntryAndReturnsTrue() {
        AtomicInteger first = new AtomicInteger();
        AtomicInteger second = new AtomicInteger();
        Menu menu = new Menu(List.of(new Menu.Entry("First", first::incrementAndGet),
                new Menu.Entry("Second", second::incrementAndGet)), "Go back");
        script("2\n");

        assertTrue(menu.runOnce());
        assertEquals(0, first.get());
        assertEquals(1, second.get());
    }

    @Test
    void runOnce_backChoice_returnsFalseAndRunsNothing() {
        AtomicInteger calls = new AtomicInteger();
        Menu menu = new Menu(List.of(new Menu.Entry("First", calls::incrementAndGet),
                new Menu.Entry("Second", calls::incrementAndGet)), "Go back");
        script("3\n");

        assertFalse(menu.runOnce());
        assertEquals(0, calls.get());
    }

    @Test
    void runOnce_printsBlankLineBeforeAndAfterTheChosenAction() {
        Menu menu = new Menu(List.of(new Menu.Entry("First", () -> System.out.println("ran"))), "Go back");
        script("1\n");

        assertTrue(menu.runOnce());

        String nl = System.lineSeparator();
        assertEquals("1. First" + nl + "2. Go back" + nl + "? " + nl + "ran" + nl + nl, out.toString());
    }

    @Test
    void runOnce_printsNumberedLabelsThenBackLabel() {
        Menu menu = new Menu(List.of(new Menu.Entry("First", () -> {}),
                new Menu.Entry("Second", () -> {})), "Go back");
        script("3\n");

        assertFalse(menu.runOnce());

        String output = out.toString();
        int first = output.indexOf("1. First");
        int second = output.indexOf("2. Second");
        int back = output.indexOf("3. Go back");
        assertTrue(first >= 0);
        assertTrue(second > first);
        assertTrue(back > second);
        assertTrue(output.endsWith("? " + System.lineSeparator()));
    }

    @Test
    void runOnce_invalidChoicesAreRepromptedWithMessage() {
        AtomicInteger calls = new AtomicInteger();
        Menu menu = new Menu(List.of(new Menu.Entry("First", calls::incrementAndGet),
                new Menu.Entry("Second", () -> {})), "Go back");
        script("0\n9\nabc\n1\n");

        assertTrue(menu.runOnce());
        assertEquals(1, calls.get());
        assertEquals(2, out.toString().split("Error: expected 1-3", -1).length - 1);
        assertTrue(out.toString().contains("Invalid input. Please enter a valid integer."));
    }

    @Test
    void runOnce_emptyEntries_onlyBackIsSelectable() {
        Menu menu = new Menu(List.of(), "Go back");
        script("2\n1\n");

        assertFalse(menu.runOnce());
        assertTrue(out.toString().contains("1. Go back"));
        assertTrue(out.toString().contains("Error: expected 1-1"));
    }

    @Test
    void nestedMenu_goingBackReturnsToParent() {
        AtomicInteger leafCalls = new AtomicInteger();
        Menu child = new Menu(List.of(new Menu.Entry("Leaf", leafCalls::incrementAndGet)), "Go back");
        Menu parent = new Menu(List.of(new Menu.Entry("Child", () -> child.runOnce())), "Exit");
        script("1\n2\n");

        assertTrue(parent.runOnce());
        assertEquals(0, leafCalls.get());

        script("2\n");
        assertFalse(parent.runOnce());
        assertEquals(0, leafCalls.get());
    }

    @Test
    void runOnce_originalEntriesChanged_usesDefensiveCopy() {
        AtomicInteger calls = new AtomicInteger();
        List<Menu.Entry> entries = new ArrayList<>();
        entries.add(new Menu.Entry("First", calls::incrementAndGet));
        Menu menu = new Menu(entries, "Go back");
        entries.clear();
        script("1\n");

        assertTrue(menu.runOnce());
        assertEquals(1, calls.get());
    }
}
