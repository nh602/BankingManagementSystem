package com.banking.database.jdbc;

import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Converts one row of a {@link ResultSet} into an object of type {@code T}.
 * The standard mappers live in {@link RowMappers}; {@link Jdbc} calls them once per row.
 *
 * @param <T> the type built from each row
 */
@FunctionalInterface
public interface RowMapper<T> {
    /**
     * @param rs a result set already positioned on a row; read columns only, and do not call
     *           {@code next()} or close it ({@link Jdbc} does both)
     * @return the object for the current row
     */
    T mapRow(ResultSet rs) throws SQLException;
}
