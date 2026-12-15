package com.banking.database.connection;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Opens connections to the application's MySQL database.
 *
 * <p>Connection settings ({@code db.url}, {@code db.user}, {@code db.password}) are read once from
 * {@code db.properties} on the classpath on the first connection request. Valid settings are cached;
 * failed loads are retried on subsequent requests. Every call creates a new connection with
 * {@link DriverManager}; there is no pooling, so callers must close what they open.
 *
 * <p>{@code DBConnection::getConnection} is the {@link ConnectionProvider} used in production
 * (see {@code Main}); tests substitute their own provider.
 */
public final class DBConnection {
    private static final Logger log = LoggerFactory.getLogger(DBConnection.class);
    private static final Configuration CONFIGURATION = new Configuration(
            () -> DBConnection.class.getClassLoader().getResourceAsStream("db.properties"));

    record Settings(String url, String user, String password) {}

    /** Loads and validates configuration without requiring a database connection. */
    static final class Configuration {
        private final Supplier<InputStream> source;
        private Settings cached;

        Configuration(Supplier<InputStream> source) {
            this.source = source;
        }

        synchronized Settings get() throws SQLException {
            if (cached != null) {
                return cached;
            }
            Properties properties = new Properties();
            try (InputStream in = source.get()) {
                if (in == null) {
                    String message = "Database configuration is missing or unreadable (db.properties)";
                    log.error(message);
                    throw new SQLException(message);
                }
                properties.load(in);
            } catch (IOException | RuntimeException e) {
                String message = "Database configuration is missing or unreadable (db.properties)";
                log.error(message, e);
                throw new SQLException(message, e);
            }
            Settings settings = new Settings(required(properties, "db.url"),
                    required(properties, "db.user"), required(properties, "db.password"));
            cached = settings;
            return settings;
        }

        private static String required(Properties properties, String key) throws SQLException {
            String value = properties.getProperty(key);
            if (value == null || value.isBlank()) {
                String message = "Database setting '" + key + "' is not set";
                log.error(message);
                throw new SQLException(message);
            }
            return value;
        }
    }

    private DBConnection() {}

    /**
     * Opens a new connection using the settings from {@code db.properties}.
     *
     * @return a new, open connection; the caller must close it
     * @throws SQLException if configuration is missing or invalid, the database cannot be reached,
     *         or the credentials are rejected
     */
    public static Connection getConnection() throws SQLException {
        Settings settings = CONFIGURATION.get();
        try {
            return DriverManager.getConnection(settings.url(), settings.user(), settings.password());
        } catch (RuntimeException e) {
            String message = "Unable to connect to the database";
            log.error(message, e);
            throw new SQLException(message, e);
        }
    }
}
