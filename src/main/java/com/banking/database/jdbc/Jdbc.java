package com.banking.database.jdbc;

import com.banking.database.connection.ConnectionProvider;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.banking.exception.DataAccessException;

/**
 * JDBC helpers shared by the repositories. This is where {@link PreparedStatement}s and
 * {@link ResultSet}s are opened, read and closed; repositories supply only the SQL, a {@link Binder}
 * for the parameters and a {@link RowMapper} for the rows.
 *
 * <p>Every query and update comes in two flavours:
 * <ul>
 *   <li><b>{@link ConnectionProvider} overloads</b> open and close their own connection and
 *       convert any {@link SQLException} into an unchecked {@link DataAccessException}
 *       (queries) or let it propagate (updates, so the caller can inspect the error code).</li>
 *   <li><b>{@link Connection} overloads</b> run on a connection the caller owns, for use inside a
 *       {@link DbTransaction}. They never close it and let {@link SQLException} propagate.</li>
 * </ul>
 *
 * <p>The statement and result set are always closed, even when mapping fails.
 */
public final class Jdbc {
    private static final Logger log = LoggerFactory.getLogger(Jdbc.class);

    private Jdbc() {
    }

    /**
     * Runs a query on its own connection and maps the first row.
     *
     * @param connections source of the connection, which is closed afterwards
     * @param sql the query, with {@code ?} placeholders
     * @param binder sets the placeholders
     * @param mapper converts the first row to a {@code T}
     * @param errorMessage context for the {@link DataAccessException} if the query fails
     * @return the mapped first row, or {@code null} if there are no rows (callers decide whether
     *         that is an error)
     * @throws DataAccessException if the query fails
     */
    public static <T> T queryOne(ConnectionProvider connections, String sql, Binder binder,
            RowMapper<T> mapper, String errorMessage) {
        try (Connection conn = connections.getConnection()) {
            return queryOne(conn, sql, binder, mapper);
        } catch (SQLException e) {
            throw translate(e, errorMessage);
        }
    }

    /**
     * Maps the first row on a caller-owned connection, which is left open.
     *
     * @return the mapped first row, or {@code null} if there are no rows
     * @throws SQLException if the query fails
     */
    public static <T> T queryOne(Connection conn, String sql, Binder binder,
            RowMapper<T> mapper) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            binder.bind(ps);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapper.mapRow(rs) : null;
            }
        }
    }

    /**
     * Runs a query on its own connection and maps every row, in the order the database returns them.
     *
     * @param errorMessage context for the {@link DataAccessException} if the query fails
     * @return the mapped rows; an empty list (never {@code null}) if there are none
     * @throws DataAccessException if the query fails
     */
    public static <T> List<T> queryList(ConnectionProvider connections, String sql, Binder binder,
            RowMapper<T> mapper, String errorMessage) {
        try (Connection conn = connections.getConnection()) {
            return queryList(conn, sql, binder, mapper);
        } catch (SQLException e) {
            throw translate(e, errorMessage);
        }
    }

    /**
     * Maps every row on a caller-owned connection, which is left open.
     *
     * @return the mapped rows; an empty list (never {@code null}) if there are none
     * @throws SQLException if the query fails
     */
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

    /**
     * Executes an INSERT, UPDATE or DELETE on a caller-owned connection, which is left open.
     *
     * @return the number of rows affected
     * @throws SQLException if the statement fails; use the {@code is...} methods below to
     *         recognise specific causes
     */
    public static int executeUpdate(Connection conn, String sql, Binder binder) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            binder.bind(ps);
            return ps.executeUpdate();
        }
    }

    /**
     * Executes an INSERT, UPDATE or DELETE on its own connection, which is closed afterwards.
     *
     * @return the number of rows affected
     * @throws SQLException if the statement fails
     */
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

    /** @return true if the failure was a duplicate value in a UNIQUE or PRIMARY key column (e.g. an email already registered) */
    public static boolean isDuplicateKey(SQLException e) {
        return e.getErrorCode() == MYSQL_DUPLICATE_KEY;
    }

    /** @return true if an insert or update pointed at a parent row that does not exist (e.g. an account for an unknown customer) */
    public static boolean isForeignKeyViolation(SQLException e) {
        return e.getErrorCode() == MYSQL_FOREIGN_KEY_FAIL;
    }

    /** @return true if a delete was refused because other rows still reference it (e.g. a customer who still has accounts) */
    public static boolean isReferencedRowViolation(SQLException e) {
        return e.getErrorCode() == MYSQL_REFERENCED_ROW;
    }

    /**
     * Logs a SQLException and wraps it in an unchecked {@link DataAccessException}, keeping the
     * database's own reason in the message so it is not lost.
     *
     * @param e the original failure; becomes the cause
     * @param context what the application was doing, e.g. "Deposit failed"
     * @return the exception to throw
     */
    public static DataAccessException translate(SQLException e, String context) {
        log.error("{} (SQLState={}, errorCode={})", context, e.getSQLState(), e.getErrorCode(), e);
        return new DataAccessException(context + ": " + e.getMessage(), e);
    }
}
