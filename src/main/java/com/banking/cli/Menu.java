package com.banking.cli;

import java.util.List;

public final class Menu {
    public record Entry(String label, Runnable action) {}

    private final List<Entry> entries;
    private final String backLabel;

    public Menu(List<Entry> entries, String backLabel) {
        this.entries = List.copyOf(entries);
        this.backLabel = backLabel;
    }

    /** Runs a selected action, or returns false when the back entry is chosen. */
    public boolean runOnce() {
        for (int i = 0; i < entries.size(); i++) {
            System.out.println((i + 1) + ". " + entries.get(i).label());
        }
        int backChoice = entries.size() + 1;
        System.out.println(backChoice + ". " + backLabel);

        while (true) {
            int choice = ConsoleInput.getIntInput("? ");
            if (choice == backChoice) {
                return false;
            }
            if (choice >= 1 && choice <= entries.size()) {
                entries.get(choice - 1).action().run();
                return true;
            }
            System.out.println("Error: expected 1-" + backChoice);
        }
    }
}
