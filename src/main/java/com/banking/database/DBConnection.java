package com.banking.database;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Opens connections to the application's MySQL database.
 *
 * <p>Connection settings ({@code db.url}, {@code db.user}, {@code db.password}) are read once from
 * {@code db.properties} on the classpath when the class is first loaded; if the file is missing the
 * class fails to initialise. Every call creates a new connection with {@link DriverManager}; there is
 * no pooling, so callers must close what they open.
 *
 * <p>{@code DBConnection::getConnection} is the {@link ConnectionProvider} used in production
 * (see {@code Main}); tests substitute their own provider.
 */
public final class DBConnection {
    private static final Logger log = LoggerFactory.getLogger(DBConnection.class);
    private static final Properties PROPS = new Properties();

    static {
        try (InputStream in = DBConnection.class.getClassLoader().getResourceAsStream("db.properties")) {
            if (in == null) {
                log.error("db.properties not found on classpath");
                throw new IllegalStateException("db.properties not found on classpath");
            }
            PROPS.load(in);
        } catch (IOException e) {
            log.error("Failed to read db.properties", e);
            throw new ExceptionInInitializerError(e);
        }
    }

    private DBConnection() {}

    /**
     * Opens a new connection using the settings from {@code db.properties}.
     *
     * @return a new, open connection; the caller must close it
     * @throws SQLException if the database cannot be reached or the credentials are rejected
     */
    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(
                PROPS.getProperty("db.url"),
                PROPS.getProperty("db.user"),
                PROPS.getProperty("db.password"));
    }
}
