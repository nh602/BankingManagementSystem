package com.banking.cli;

import java.util.List;

/**
 * A reusable numbered console menu. Each option pairs a label with an action;
 * a final "back/exit" option is added automatically.
 */
public final class Menu {
    // One menu option: text shown to the user + code to run when picked (a Runnable is a no-arg lambda)
    public record Entry(String label, Runnable action) {}

    // The options, in display order
    private final List<Entry> entries;
    // Text for the last option (e.g. "Back" or "Exit")
    private final String backLabel;

    public Menu(List<Entry> entries, String backLabel) {
        // Immutable copy so outside code can't change the menu later
        this.entries = List.copyOf(entries);
        this.backLabel = backLabel;
    }

    /** Runs a selected action, or returns false when the back entry is chosen. */
    public boolean runOnce() {
        // Print options as 1..N (list index + 1)
        for (int i = 0; i < entries.size(); i++) {
            System.out.println((i + 1) + ". " + entries.get(i).label());
        }
        // Back option is always numbered after the last entry
        int backChoice = entries.size() + 1;
        System.out.println(backChoice + ". " + backLabel);

        // Keep asking until the user enters a valid number
        while (true) {
            int choice = ConsoleInput.getIntInput("? ");
            if (choice == backChoice) {
                System.out.println(); // blank line so the next screen is visually distinct
                return false; // caller should leave this menu
            }
            if (choice >= 1 && choice <= entries.size()) {
                System.out.println(); // blank line between the choice and the action's prompts
                entries.get(choice - 1).action().run(); // run the chosen action
                System.out.println(); // blank line between this interaction and the next menu
                return true; // stay in the menu (caller loops)
            }
            ConsoleOutput.println("Error: expected 1-" + backChoice);
        }
    }
}
