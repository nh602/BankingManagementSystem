package com.banking;

import java.util.NoSuchElementException;

import com.banking.cli.MainMenu;
import com.banking.cli.Menu;
import com.banking.database.DBConnection;
import com.banking.service.DefaultBankService;
import com.mysql.cj.jdbc.AbandonedConnectionCleanupThread;

public class Main {
    public static void main(String[] args) {
        try {
            run(MainMenu.create(new DefaultBankService(DBConnection::getConnection)));
        } finally {
            // Connector/J starts a cleanup thread on first connection; under exec:java
            // the launcher waits ~15s for it, which looks like a hang on exit.
            AbandonedConnectionCleanupThread.uncheckedShutdown();
        }
    }

    static void run(Menu topLevel) {
        try {
            while (topLevel.runOnce()) {
                // Return to the top menu after each operation or submenu back choice.
            }
        } catch (NoSuchElementException e) {
            System.out.println("Input closed. Goodbye.");
        }
    }
}
