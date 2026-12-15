package com.banking.database.jdbc;

import com.banking.database.connection.ConnectionProvider;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.SQLException;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import com.banking.exception.DataAccessException;
import com.banking.model.Customer;
import com.banking.support.JdbcMockTest;

class JdbcTest extends JdbcMockTest {

    private static final String SQL = "SELECT 1";

    @Test
    void executeUpdate_connection_returnsRowCountBindsAndLeavesConnectionOpen() throws SQLException {
        when(ps.executeUpdate()).thenReturn(3);

        int result = Jdbc.executeUpdate(conn, SQL, p -> p.setLong(1, 9L));

        assertEquals(3, result);
        verify(ps).setLong(1, 9L);
        verify(ps).close();
        verify(conn, never()).close();
    }

    @Test
    void executeUpdate_provider_closesConnection() throws SQLException {
        when(ps.executeUpdate()).thenReturn(3);

        int result = Jdbc.executeUpdate(connections, SQL, p -> p.setLong(1, 9L));

        assertEquals(3, result);
        verify(ps).setLong(1, 9L);
        verify(ps).close();
        verify(conn).close();
    }

    @Test
    void executeUpdate_sqlFailure_propagatesSameSqlException() throws SQLException {
        SQLException boom = sqlError(1);
        when(ps.executeUpdate()).thenThrow(boom);

        assertSame(boom, assertThrows(SQLException.class,
            () -> Jdbc.executeUpdate(conn, SQL, p -> { })));
        verify(conn, never()).close();

        assertSame(boom, assertThrows(SQLException.class,
            () -> Jdbc.executeUpdate(connections, SQL, p -> { })));
        verify(conn).close();
    }

    @Test
    void queryOne_connection_mapsFirstRowOrReturnsNullAndLeavesConnectionOpen() throws SQLException {
        when(rs.next()).thenReturn(true, false);
        stubCustomerRow(9L, "Ada", "ada@example.com", "5551234567");

        Customer result = Jdbc.queryOne(conn, SQL, p -> p.setLong(1, 9L), RowMappers.CUSTOMER);

        assertEquals(new Customer(9L, "Ada", "ada@example.com", "5551234567"), result);
        verify(ps).setLong(1, 9L);
        verify(rs).close();
        verify(ps).close();
        assertNull(Jdbc.queryOne(conn, SQL, p -> { }, RowMappers.CUSTOMER));
        verify(conn, never()).close();
    }

    @Test
    void queryList_connection_mapsEveryRow() throws SQLException {
        when(rs.next()).thenReturn(true, true, true, false);
        when(rs.getString("name")).thenReturn("a", "b", "c");

        List<String> result = Jdbc.queryList(conn, SQL, p -> p.setLong(1, 9L),
            r -> r.getString("name"));

        assertEquals(List.of("a", "b", "c"), result);
        verify(ps).setLong(1, 9L);
        verify(rs).close();
        verify(ps).close();
        verify(conn, never()).close();
    }

    @Test
    void isReferencedRowViolation_matchesOnly1451() {
        assertTrue(Jdbc.isReferencedRowViolation(sqlError(MYSQL_REFERENCED_ROW)));
        assertFalse(Jdbc.isReferencedRowViolation(sqlError(MYSQL_FOREIGN_KEY_FAIL)));
        assertFalse(Jdbc.isReferencedRowViolation(sqlError(MYSQL_DUPLICATE_KEY)));
    }

    @Test
    void queryOne_rowPresent_returnsMappedRowAndBindsParameters() throws SQLException {
        when(rs.next()).thenReturn(true);
        when(rs.getString("name")).thenReturn("Ada");

        String result = Jdbc.queryOne(connections, SQL, p -> p.setLong(1, 42L),
            r -> r.getString("name"), "ctx");

        assertEquals("Ada", result);
        verify(ps).setLong(1, 42L);
    }

    @Test
    void queryOne_noRows_returnsNull() throws SQLException {
        when(rs.next()).thenReturn(false);

        assertNull(Jdbc.queryOne(connections, SQL, p -> { }, r -> "never", "ctx"));
    }

    @Test
    void queryOne_closesResultSetStatementAndConnection() throws SQLException {
        when(rs.next()).thenReturn(false);

        Jdbc.queryOne(connections, SQL, p -> { }, r -> "never", "ctx");

        InOrder order = inOrder(rs, ps, conn);
        order.verify(rs).close();
        order.verify(ps).close();
        order.verify(conn).close();
    }

    @Test
    void queryOne_sqlException_isWrappedWithContextAndCause() throws SQLException {
        SQLException boom = sqlError(1);
        when(ps.executeQuery()).thenThrow(boom);

        DataAccessException e = assertThrows(DataAccessException.class,
            () -> Jdbc.queryOne(connections, SQL, p -> { }, r -> "x", "Lookup failed"));

        assertEquals("Lookup failed: db says no", e.getMessage());
        assertSame(boom, e.getCause());
        verify(conn).close();
    }

    @Test
    void queryOne_connectionUnavailable_isWrapped() {
        ConnectionProvider broken = () -> { throw sqlError(2); };

        assertThrows(DataAccessException.class,
            () -> Jdbc.queryOne(broken, SQL, p -> { }, r -> "x", "ctx"));
    }

    @Test
    void queryOne_binderFailure_isWrapped() throws SQLException {
        assertThrows(DataAccessException.class, () -> Jdbc.queryOne(connections, SQL, p -> {
            throw sqlError(3);
        }, r -> "x", "ctx"));
    }

    @Test
    void queryList_mapsEveryRowInOrder() throws SQLException {
        when(rs.next()).thenReturn(true, true, true, false);
        when(rs.getString("name")).thenReturn("a", "b", "c");

        List<String> result = Jdbc.queryList(connections, SQL, p -> { }, r -> r.getString("name"), "ctx");

        assertEquals(List.of("a", "b", "c"), result);
    }

    @Test
    void queryList_noRows_returnsEmptyList() throws SQLException {
        when(rs.next()).thenReturn(false);

        assertTrue(Jdbc.queryList(connections, SQL, p -> { }, r -> "x", "ctx").isEmpty());
    }

    @Test
    void queryList_withoutBinder_runsQuery() throws SQLException {
        when(rs.next()).thenReturn(true, false);

        List<String> result = Jdbc.queryList(connections, SQL, r -> "row", "ctx");

        assertEquals(List.of("row"), result);
    }

    @Test
    void queryList_sqlException_isWrapped() throws SQLException {
        when(ps.executeQuery()).thenThrow(sqlError(4));

        DataAccessException e = assertThrows(DataAccessException.class,
            () -> Jdbc.queryList(connections, SQL, r -> "x", "List failed"));

        assertTrue(e.getMessage().startsWith("List failed"));
    }

    @Test
    void queryList_mapperFailure_isWrappedAndResourcesClosed() throws SQLException {
        when(rs.next()).thenReturn(true);

        assertThrows(DataAccessException.class, () -> Jdbc.queryList(connections, SQL, p -> { }, r -> {
            throw sqlError(5);
        }, "ctx"));

        verify(rs).close();
        verify(conn).close();
    }

    @Test
    void isDuplicateKey_matchesOnlyMysqlCode1062() {
        assertTrue(Jdbc.isDuplicateKey(sqlError(1062)));
        assertFalse(Jdbc.isDuplicateKey(sqlError(1452)));
        assertFalse(Jdbc.isDuplicateKey(sqlError(0)));
    }

    @Test
    void isForeignKeyViolation_matchesOnlyMysqlCode1452() {
        assertTrue(Jdbc.isForeignKeyViolation(sqlError(1452)));
        assertFalse(Jdbc.isForeignKeyViolation(sqlError(1062)));
    }

    @Test
    void translate_keepsContextDatabaseMessageAndCause() {
        SQLException cause = sqlError(7);

        DataAccessException e = Jdbc.translate(cause, "ctx");

        assertEquals("ctx: db says no", e.getMessage());
        assertSame(cause, e.getCause());
    }
}
