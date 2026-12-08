package com.banking.cli;

import java.math.BigDecimal;

import java.util.Scanner;

public final class ConsoleInput {
    private ConsoleInput() {
    }

    private static Scanner scanner = new Scanner(System.in);

    /** Replace the input source (used by tests to script input). */
    public static void setScanner(Scanner newScanner) {
        scanner = newScanner;
    }

    public static String getInput(String prompt) {
        System.out.print(prompt);
        return scanner.nextLine();
    }

    // Get input with length validation
    public static String getInput(String prompt, int minLength, int maxLength) {
        while (true) {
            String input = getInput(prompt);
            if (input.length() >= minLength && input.length() <= maxLength) {
                return input;
            } else {
                System.out.println("Input must be between " + minLength + " and " + maxLength + " characters long.");
            }
        }
    }

    public static int getIntInput(String prompt) {
        while (true) {
            try {
                return Integer.parseInt(getInput(prompt));
            } catch (NumberFormatException e) {
                System.out.println("Invalid input. Please enter a valid integer.");
            }
        }
    }

    public static long getLongInput(String prompt) {
        while (true) {
            try {
                return Long.parseLong(getInput(prompt).trim());
            } catch (NumberFormatException e) {
                System.out.println("Invalid input. Please enter a valid whole number.");
            }
        }
    }

    public static BigDecimal getMoneyInput(String prompt) {
        while (true) {
            try {
                return new BigDecimal(getInput(prompt).trim());
            } catch (NumberFormatException e) {
                System.out.println("Invalid input. Please enter a valid number.");
            }
        }
    }

    /** Prompts until the user enters an amount that is zero or greater. */
    public static BigDecimal getNonNegativeMoneyInput(String prompt) {
        while (true) {
            BigDecimal amount = getMoneyInput(prompt);
            if (amount.signum() >= 0) {
                return amount;
            }
            System.out.println("Amount cannot be negative.");
        }
    }

    /** Prompts until the user enters an amount greater than zero. */
    public static BigDecimal getPositiveMoneyInput(String prompt) {
        while (true) {
            BigDecimal amount = getMoneyInput(prompt);
            if (amount.signum() > 0) {
                return amount;
            }
            System.out.println("Amount must be greater than zero.");
        }
    }

    /** Shows a numbered menu of the enum's constants and prompts until one is chosen. */
    public static <E extends Enum<E>> E getEnumInput(String prompt, Class<E> type) {
        E[] values = type.getEnumConstants();
        while (true) {
            for (int i = 0; i < values.length; i++) {
                System.out.println((i + 1) + ". " + values[i].name());
            }
            int choice = getIntInput(prompt);
            if (choice >= 1 && choice <= values.length) {
                return values[choice - 1];
            }
            System.out.println("Error: expected 1-" + values.length);
        }
    }
}
