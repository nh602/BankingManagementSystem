package com.banking.database.connection;

import java.sql.Connection;
import java.sql.SQLException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Owns one JDBC transaction on its own connection, so several statements succeed or fail together.
 *
 * <p>Use it in try-with-resources. Closing without a successful {@link #commit()} rolls back, so
 * any exception thrown inside the block undoes every statement run on {@link #connection()}:
 * <pre>{@code
 * try (DbTransaction tx = DbTransaction.begin(connections)) {
 *     // run statements on tx.connection()
 *     tx.commit();
 * }
 * }</pre>
 *
 * <p>Closing also restores auto-commit and closes the connection. If more than one of those steps
 * fails, the first failure is thrown and the others are attached as suppressed exceptions.
 */
public final class DbTransaction implements AutoCloseable {
    private static final Logger log = LoggerFactory.getLogger(DbTransaction.class);

    private final Connection conn;
    private boolean committed;

    private DbTransaction(Connection conn) {
        this.conn = conn;
    }

    /**
     * Opens a connection and switches it to manual commit.
     *
     * @param connections where to obtain the connection
     * @return a transaction that now owns the connection
     * @throws SQLException if the connection cannot be opened or configured; the connection is
     *         closed again before the exception is thrown
     */
    public static DbTransaction begin(ConnectionProvider connections) throws SQLException {
        Connection conn = connections.getConnection();
        try {
            conn.setAutoCommit(false);
            return new DbTransaction(conn);
        } catch (SQLException failure) {
            try {
                conn.close();
            } catch (SQLException closeFailure) {
                failure.addSuppressed(closeFailure);
            }
            throw failure;
        }
    }

    /** @return the transaction's connection; run statements on it, but let this class close it */
    public Connection connection() {
        return conn;
    }

    /**
     * Makes every statement run so far permanent. If this throws, the transaction is not marked
     * committed, so {@link #close()} will roll back.
     */
    public void commit() throws SQLException {
        conn.commit();
        committed = true;
    }

    /** Rolls back if {@link #commit()} did not succeed, then restores auto-commit and closes the connection. */
    @Override
    public void close() throws SQLException {
        SQLException failure = null;
        if (!committed) {
            log.debug("Rolling back transaction");
            try {
                conn.rollback();
            } catch (SQLException rollbackFailure) {
                failure = rollbackFailure;
            }
        }

        try {
            conn.setAutoCommit(true);
        } catch (SQLException restoreFailure) {
            if (failure == null) {
                failure = restoreFailure;
            } else {
                failure.addSuppressed(restoreFailure);
            }
        }

        try {
            conn.close();
        } catch (SQLException closeFailure) {
            if (failure == null) {
                failure = closeFailure;
            } else {
                failure.addSuppressed(closeFailure);
            }
        }

        if (failure != null) {
            throw failure;
        }
    }
}
