package com.banking.database;

import java.sql.Connection;
import java.sql.SQLException;

/** Supplies JDBC connections; lets tests inject a mocked Connection. */
@FunctionalInterface
public interface ConnectionProvider {
    Connection getConnection() throws SQLException;
}
