package com.banking.database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.banking.exception.DataAccessException;

/** Small JDBC helpers shared by the repositories. */
public final class Jdbc {
    private static final Logger log = LoggerFactory.getLogger(Jdbc.class);

    private Jdbc() {
    }

    /** Runs a query and maps the first row, or returns null if there are no rows. */
    public static <T> T queryOne(ConnectionProvider connections, String sql, Binder binder,
            RowMapper<T> mapper, String errorMessage) {
        try (Connection conn = connections.getConnection()) {
            return queryOne(conn, sql, binder, mapper);
        } catch (SQLException e) {
            throw translate(e, errorMessage);
        }
    }

    /** Maps the first row without closing the caller-owned connection. */
    public static <T> T queryOne(Connection conn, String sql, Binder binder,
            RowMapper<T> mapper) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            binder.bind(ps);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapper.mapRow(rs) : null;
            }
        }
    }

    /** Runs a query and maps every row, returning an empty list if there are none. */
    public static <T> List<T> queryList(ConnectionProvider connections, String sql, Binder binder,
            RowMapper<T> mapper, String errorMessage) {
        try (Connection conn = connections.getConnection()) {
            return queryList(conn, sql, binder, mapper);
        } catch (SQLException e) {
            throw translate(e, errorMessage);
        }
    }

    /** Maps every row without closing the caller-owned connection. */
    public static <T> List<T> queryList(Connection conn, String sql, Binder binder,
            RowMapper<T> mapper) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            binder.bind(ps);

            try (ResultSet rs = ps.executeQuery()) {
                List<T> results = new ArrayList<>();
                while (rs.next()) {
                    results.add(mapper.mapRow(rs));
                }
                return results;
            }
        }
    }

    /** Executes a write without closing the caller-owned connection. */
    public static int executeUpdate(Connection conn, String sql, Binder binder) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            binder.bind(ps);
            return ps.executeUpdate();
        }
    }

    /** Executes a write, opening and closing its own connection. */
    public static int executeUpdate(ConnectionProvider connections, String sql, Binder binder)
            throws SQLException {
        try (Connection conn = connections.getConnection()) {
            return executeUpdate(conn, sql, binder);
        }
    }

    /** Same as {@link #queryList} for queries with no parameters to bind. */
    public static <T> List<T> queryList(ConnectionProvider connections, String sql,
            RowMapper<T> mapper, String errorMessage) {
        return queryList(connections, sql, ps -> {
        }, mapper, errorMessage);
    }

    /** MySQL error code for a duplicate value in a UNIQUE/PRIMARY key. */
    private static final int MYSQL_DUPLICATE_KEY = 1062;
    /** MySQL error code for a foreign key violation on insert/update. */
    private static final int MYSQL_FOREIGN_KEY_FAIL = 1452;
    /** MySQL error code for a row still referenced by a foreign key. */
    private static final int MYSQL_REFERENCED_ROW = 1451;

    public static boolean isDuplicateKey(SQLException e) {
        return e.getErrorCode() == MYSQL_DUPLICATE_KEY;
    }

    public static boolean isForeignKeyViolation(SQLException e) {
        return e.getErrorCode() == MYSQL_FOREIGN_KEY_FAIL;
    }

    public static boolean isReferencedRowViolation(SQLException e) {
        return e.getErrorCode() == MYSQL_REFERENCED_ROW;
    }

    /** Wraps a SQLException, keeping the database's own reason in the message so it is not lost. */
    public static DataAccessException translate(SQLException e, String context) {
        log.error("{} (SQLState={}, errorCode={})", context, e.getSQLState(), e.getErrorCode(), e);
        return new DataAccessException(context + ": " + e.getMessage(), e);
    }
}
