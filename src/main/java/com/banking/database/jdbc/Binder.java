package com.banking.database.jdbc;

import java.sql.PreparedStatement;
import java.sql.SQLException;

/**
 * Fills in the {@code ?} placeholders of a prepared statement, for example
 * {@code ps -> ps.setLong(1, accountNumber)}. Parameter indexes start at 1.
 */
@FunctionalInterface
public interface Binder {
    /** @param ps the statement whose parameters to set; do not execute or close it */
    void bind(PreparedStatement ps) throws SQLException;
}
