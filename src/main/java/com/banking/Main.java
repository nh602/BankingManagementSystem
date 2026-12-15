package com.banking;

import com.banking.database.connection.DBConnection;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.NoSuchElementException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.banking.cli.MainMenu;
import com.banking.cli.Menu;
import com.banking.database.connection.ConnectionProvider;
import com.banking.service.DefaultBankService;
import com.mysql.cj.jdbc.AbandonedConnectionCleanupThread;

public class Main {
    private static final Logger log = LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) {
        int exitCode = 0;
        try {
            if (checkDatabase(DBConnection::getConnection)) {
                run(MainMenu.create(new DefaultBankService(DBConnection::getConnection)));
            } else {
                exitCode = 1;
            }
        } finally {
            // Connector/J starts a cleanup thread on first connection; under exec:java
            // the launcher waits ~15s for it, which looks like a hang on exit.
            AbandonedConnectionCleanupThread.uncheckedShutdown();
        }
        System.exit(exitCode);
    }

    static boolean checkDatabase(ConnectionProvider connections) {
        try (Connection connection = connections.getConnection()) {
            return true;
        } catch (SQLException | RuntimeException | LinkageError e) {
            log.error("Database startup check failed", e);
            System.out.println("Unable to connect to the database. Make sure MySQL is running "
                    + "and db.properties is correct. See logs/banking.log for details.");
            return false;
        }
    }

    static void run(Menu topLevel) {
        while (true) {
            try {
                if (!topLevel.runOnce()) {
                    return;
                }
            } catch (NoSuchElementException e) {
                System.out.println("Input closed. Goodbye.");
                return;
            } catch (RuntimeException | LinkageError e) {
                log.error("Unexpected menu error", e);
                System.out.println("An unexpected error occurred. Please try again; "
                        + "details were written to the log.");
            }
        }
    }
}
