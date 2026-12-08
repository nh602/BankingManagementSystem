package com.banking.database;

import java.sql.Connection;
import java.sql.SQLException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Owns a JDBC transaction, rolling back on close unless commit succeeds. */
public final class DbTransaction implements AutoCloseable {
    private static final Logger log = LoggerFactory.getLogger(DbTransaction.class);

    private final Connection conn;
    private boolean committed;

    private DbTransaction(Connection conn) {
        this.conn = conn;
    }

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

    public Connection connection() {
        return conn;
    }

    public void commit() throws SQLException {
        conn.commit();
        committed = true;
    }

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
