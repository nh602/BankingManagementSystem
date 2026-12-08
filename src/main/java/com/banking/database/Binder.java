package com.banking.database;

import java.sql.PreparedStatement;
import java.sql.SQLException;

/** Binds the parameters of a prepared statement. */
@FunctionalInterface
public interface Binder {
    void bind(PreparedStatement ps) throws SQLException;
}
