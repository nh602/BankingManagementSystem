package com.banking.database.connection;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Supplies JDBC connections. Repositories depend on this instead of calling
 * {@link DBConnection} directly, so tests can inject a mocked {@link Connection}.
 *
 * <p>Each call must return a connection the caller is allowed to close.
 */
@FunctionalInterface
public interface ConnectionProvider {
    /** @return an open connection that the caller must close */
    Connection getConnection() throws SQLException;
}
