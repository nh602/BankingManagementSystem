package com.banking.database.connection;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.sql.SQLException;

import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import com.banking.support.JdbcMockTest;

class DbTransactionTest extends JdbcMockTest {

    @Test
    void commitedTransaction_commitsThenRestoresAutoCommitThenClosesWithoutRollback() throws SQLException {
        try (DbTransaction tx = DbTransaction.begin(connections)) {
            assertSame(conn, tx.connection());
            tx.commit();
        }

        InOrder order = inOrder(conn);
        order.verify(conn).setAutoCommit(false);
        order.verify(conn).commit();
        order.verify(conn).setAutoCommit(true);
        order.verify(conn).close();
        verify(conn, never()).rollback();
    }

    @Test
    void closeWithoutCommit_rollsBackRestoresAutoCommitAndCloses() throws SQLException {
        try (DbTransaction tx = DbTransaction.begin(connections)) {
            assertSame(conn, tx.connection());
        }

        InOrder order = inOrder(conn);
        order.verify(conn).rollback();
        order.verify(conn).setAutoCommit(true);
        order.verify(conn).close();
        verify(conn, never()).commit();
    }

    @Test
    void bodyThrows_rollsBackAndOriginalExceptionPropagates() throws SQLException {
        IllegalStateException original = new IllegalStateException("body failed");

        assertSame(original, assertThrows(IllegalStateException.class, () -> {
            try (DbTransaction tx = DbTransaction.begin(connections)) {
                throw original;
            }
        }));

        InOrder order = inOrder(conn);
        order.verify(conn).rollback();
        order.verify(conn).setAutoCommit(true);
        order.verify(conn).close();
    }

    @Test
    void rollbackFails_originalStaysPrimaryAndRollbackFailureIsSuppressed() throws SQLException {
        IllegalStateException original = new IllegalStateException("body failed");
        SQLException rollbackFailure = sqlError(1);
        doThrow(rollbackFailure).when(conn).rollback();

        assertSame(original, assertThrows(IllegalStateException.class, () -> {
            try (DbTransaction tx = DbTransaction.begin(connections)) {
                throw original;
            }
        }));

        assertArrayEquals(new Throwable[] { rollbackFailure }, original.getSuppressed());
        verify(conn).setAutoCommit(true);
        verify(conn).close();
    }

    @Test
    void rollbackFailsWithNoOtherException_closeThrowsTheRollbackFailureButStillClosesConnection()
            throws SQLException {
        SQLException rollbackFailure = sqlError(1);
        doThrow(rollbackFailure).when(conn).rollback();

        assertSame(rollbackFailure, assertThrows(SQLException.class, () -> {
            try (DbTransaction tx = DbTransaction.begin(connections)) {
                assertSame(conn, tx.connection());
            }
        }));

        verify(conn).setAutoCommit(true);
        verify(conn).close();
    }

    @Test
    void commitFails_closeRollsBack() throws SQLException {
        SQLException commitFailure = sqlError(1);
        doThrow(commitFailure).when(conn).commit();

        assertSame(commitFailure, assertThrows(SQLException.class, () -> {
            try (DbTransaction tx = DbTransaction.begin(connections)) {
                tx.commit();
            }
        }));

        InOrder order = inOrder(conn);
        order.verify(conn).commit();
        order.verify(conn).rollback();
        order.verify(conn).setAutoCommit(true);
        order.verify(conn).close();
    }

    @Test
    void begin_setAutoCommitFails_closesConnectionAndRethrows() throws SQLException {
        SQLException beginFailure = sqlError(1);
        doThrow(beginFailure).when(conn).setAutoCommit(false);

        assertSame(beginFailure, assertThrows(SQLException.class, () -> DbTransaction.begin(connections)));

        verify(conn).close();
    }

    @Test
    void begin_connectionUnavailable_propagatesSqlException() {
        SQLException connectionFailure = sqlError(1);

        assertSame(connectionFailure, assertThrows(SQLException.class, () -> DbTransaction.begin(() -> {
            throw connectionFailure;
        })));
    }

    @Test
    void close_multipleCleanupFailures_preservesFirstAndSuppressesLaterFailures() throws SQLException {
        SQLException rollbackFailure = sqlError(1);
        SQLException restoreFailure = sqlError(2);
        SQLException closeFailure = sqlError(3);
        DbTransaction tx = DbTransaction.begin(connections);
        doThrow(rollbackFailure).when(conn).rollback();
        doThrow(restoreFailure).when(conn).setAutoCommit(true);
        doThrow(closeFailure).when(conn).close();

        assertSame(rollbackFailure, assertThrows(SQLException.class, tx::close));
        assertArrayEquals(new Throwable[] { restoreFailure, closeFailure }, rollbackFailure.getSuppressed());
    }

    @Test
    void close_autoCommitRestoreFailsAfterCommit_stillClosesAndSuppressesCloseFailure() throws SQLException {
        SQLException restoreFailure = sqlError(1);
        SQLException closeFailure = sqlError(2);
        DbTransaction tx = DbTransaction.begin(connections);
        doThrow(restoreFailure).when(conn).setAutoCommit(true);
        doThrow(closeFailure).when(conn).close();
        tx.commit();

        assertSame(restoreFailure, assertThrows(SQLException.class, tx::close));
        assertArrayEquals(new Throwable[] { closeFailure }, restoreFailure.getSuppressed());
        verify(conn, never()).rollback();
    }

    @Test
    void begin_cleanupFails_preservesBeginFailureAndSuppressesCloseFailure() throws SQLException {
        SQLException beginFailure = sqlError(1);
        SQLException closeFailure = sqlError(2);
        doThrow(beginFailure).when(conn).setAutoCommit(false);
        doThrow(closeFailure).when(conn).close();

        assertSame(beginFailure, assertThrows(SQLException.class, () -> DbTransaction.begin(connections)));
        assertArrayEquals(new Throwable[] { closeFailure }, beginFailure.getSuppressed());
    }
}
