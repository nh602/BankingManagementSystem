package com.banking;

import com.banking.database.connection.DBConnection;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.NoSuchElementException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.banking.cli.ConsoleOutput;
import com.banking.cli.MainMenu;
import com.banking.cli.Menu;
import com.banking.database.connection.ConnectionProvider;
import com.banking.service.DefaultBankService;
import com.mysql.cj.jdbc.AbandonedConnectionCleanupThread;

public class Main {
    private static final Logger log = LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) {
        // 0 = success; set to 1 below if the database is unreachable at startup.
        int exitCode = 0;
        try {
            // Startup check: try opening (and immediately closing) one connection
            // so we fail fast with a friendly message if MySQL isn't available.
            if (checkDatabase(DBConnection::getConnection)) {
                // Build the service (talks to the DB through the connection supplier),
                // wrap it in the main menu, and run the menu loop until the user quits.
                run(MainMenu.create(new DefaultBankService(DBConnection::getConnection)));
            } else {
                // Database check failed; skip the menu and exit with an error code.
                exitCode = 1;
            }
        } finally {
            // Runs no matter how the try block ends (normal finish, DB check failure,
            // or an uncaught exception), so the cleanup thread is always shut down.
            // Connector/J starts a cleanup thread on first connection; under exec:java
            // the launcher waits ~15s for it, which looks like a hang on exit.
            AbandonedConnectionCleanupThread.uncheckedShutdown();
        }
        // Terminate the JVM with the chosen status code (0 = OK, 1 = DB error).
        // Only reached if no uncaught exception escaped the try block above.
        System.exit(exitCode);
    }

    static boolean checkDatabase(ConnectionProvider connections) {
        try (Connection connection = connections.getConnection()) {
            return true;
        } catch (SQLException | RuntimeException | LinkageError e) {
            log.error("Database startup check failed", e);
            ConsoleOutput.println("Unable to connect to the database. Make sure MySQL is running "
                    + "and db.properties is correct. See logs/banking.log for details.");
            return false;
        }
    }

    // After checks pass, run the menu loop until the user quits or input is closed. 
    static void run(Menu topLevel) {
        while (true) {
            try {
                if (!topLevel.runOnce()) {
                    return;
                }
            } catch (NoSuchElementException e) {
                ConsoleOutput.println("Input closed. Goodbye.");
                return;
            } catch (RuntimeException | LinkageError e) {
                log.error("Unexpected menu error", e);
                ConsoleOutput.println("An unexpected error occurred. Please try again; "
                        + "details were written to the log.");
            }
        }
    }
}
