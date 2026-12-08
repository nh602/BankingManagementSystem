package com.banking.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.banking.exception.DuplicateCustomerException;
import com.banking.exception.InvalidCustomerException;
import com.banking.model.Customer;
import com.banking.exception.DataAccessException;
import com.banking.support.JdbcMockTest;

class CustomerRepositoryTest extends JdbcMockTest {

    CustomerRepository repo;

    @BeforeEach
    void setUp() {
        repo = new CustomerRepository(connections);
    }

    // create

    @Test
    void create_insertsRowAndReturnsReloadedCustomer() throws Exception {
        ResultSet keys = mock(ResultSet.class);
        when(ps.executeUpdate()).thenReturn(1);
        when(ps.getGeneratedKeys()).thenReturn(keys);
        when(keys.next()).thenReturn(true);
        when(keys.getLong(1)).thenReturn(5L);
        when(rs.next()).thenReturn(true);
        stubCustomerRow(5L, "Ada", "ada@x.com", "555");

        Customer created = repo.create("Ada", "ada@x.com", "555");

        assertEquals(new Customer(5L, "Ada", "ada@x.com", "555"), created);
        verify(conn).prepareStatement(
            "INSERT INTO customer (name, email, phone) VALUES (?, ?, ?);", Statement.RETURN_GENERATED_KEYS);
        verify(ps).setString(1, "Ada");
        verify(ps).setString(2, "ada@x.com");
        verify(ps).setString(3, "555");
        verify(keys).close();
    }

    @Test
    void create_duplicateEmail_throwsDuplicateCustomer() throws Exception {
        when(ps.executeUpdate()).thenThrow(sqlError(MYSQL_DUPLICATE_KEY));

        DuplicateCustomerException e = assertThrows(DuplicateCustomerException.class,
            () -> repo.create("Ada", "ada@x.com", null));

        assertEquals("A customer with email 'ada@x.com' already exists.", e.getMessage());
    }

    @Test
    void create_otherSqlError_isWrapped() throws Exception {
        when(ps.executeUpdate()).thenThrow(sqlError(1));

        DataAccessException e = assertThrows(DataAccessException.class,
            () -> repo.create("Ada", null, null));

        assertEquals("Create customer failed: db says no", e.getMessage());
    }

    @Test
    void create_noRowInserted_throwsDataAccessException() throws Exception {
        when(ps.executeUpdate()).thenReturn(0);

        DataAccessException e = assertThrows(DataAccessException.class,
            () -> repo.create("Ada", null, null));

        assertEquals("Create customer failed: no row was inserted", e.getMessage());
    }

    @Test
    void create_noGeneratedKey_throwsDataAccessException() throws Exception {
        ResultSet keys = mock(ResultSet.class);
        when(ps.executeUpdate()).thenReturn(1);
        when(ps.getGeneratedKeys()).thenReturn(keys);
        when(keys.next()).thenReturn(false);

        DataAccessException e = assertThrows(DataAccessException.class,
            () -> repo.create("Ada", null, null));

        assertEquals("Create customer failed: no generated key returned", e.getMessage());
    }

    // findById / findAll

    @Test
    void findById_existing_returnsCustomer() throws Exception {
        when(rs.next()).thenReturn(true);
        stubCustomerRow(5L, "Ada", "ada@x.com", "555");

        assertEquals(new Customer(5L, "Ada", "ada@x.com", "555"), repo.findById(5L));
        verify(ps).setLong(1, 5L);
    }

    @Test
    void findById_missing_throwsInvalidCustomerNamingTheId() throws Exception {
        when(rs.next()).thenReturn(false);

        InvalidCustomerException e = assertThrows(InvalidCustomerException.class,
            () -> repo.findById(5L));

        assertEquals("No customer exists with id 5.", e.getMessage());
    }

    @Test
    void findById_sqlError_isWrapped() throws Exception {
        when(ps.executeQuery()).thenThrow(sqlError(1));

        assertThrows(DataAccessException.class, () -> repo.findById(5L));
    }

    @Test
    void findAll_returnsEveryCustomer() throws Exception {
        when(rs.next()).thenReturn(true, true, false);
        when(rs.getLong("customer_id")).thenReturn(1L, 2L);
        when(rs.getString("name")).thenReturn("Ada", "Bob");
        when(rs.getString("email")).thenReturn("a@x.com", "b@x.com");
        when(rs.getString("phone")).thenReturn(null, "555");

        assertEquals(List.of(new Customer(1L, "Ada", "a@x.com", null), new Customer(2L, "Bob", "b@x.com", "555")),
            repo.findAll());
    }

    @Test
    void findAll_empty_returnsEmptyList() throws Exception {
        when(rs.next()).thenReturn(false);

        assertEquals(List.of(), repo.findAll());
    }

    // delete / update

    @Test
    void delete_issuesDeleteForThatCustomer() throws Exception {
        when(ps.executeUpdate()).thenReturn(1);

        repo.delete(5L);

        verify(conn).prepareStatement(org.mockito.ArgumentMatchers.contains("DELETE FROM customer"));
        verify(ps).setLong(1, 5L);
        verify(ps).executeUpdate();
    }

    @Test
    void delete_sqlError_isWrapped() throws Exception {
        when(ps.executeUpdate()).thenThrow(sqlError(1));

        assertThrows(DataAccessException.class, () -> repo.delete(5L));
    }

    @Test
    void delete_unknownCustomer_throwsInvalidCustomer() throws Exception {
        when(ps.executeUpdate()).thenReturn(0);

        InvalidCustomerException e = assertThrows(InvalidCustomerException.class,
            () -> repo.delete(5L));

        assertEquals("No customer exists with id 5.", e.getMessage());
    }

    @Test
    void delete_customerWithAccounts_foreignKeyViolation_throwsInvalidCustomerWithGuidance() throws Exception {
        SQLException cause = sqlError(MYSQL_REFERENCED_ROW);
        when(ps.executeUpdate()).thenThrow(cause);

        InvalidCustomerException e = assertThrows(InvalidCustomerException.class,
            () -> repo.delete(5L));

        assertEquals("Customer 5 still has accounts; delete them first.", e.getMessage());
        assertSame(cause, e.getCause());
    }

    @Test
    void update_writesFieldsAndReturnsReloadedCustomer() throws Exception {
        when(ps.executeUpdate()).thenReturn(1);
        when(rs.next()).thenReturn(true);
        stubCustomerRow(5L, "Ada L", "ada@x.com", "555");

        Customer updated = repo.update(5L, "Ada L", "ada@x.com", "555");

        assertEquals(new Customer(5L, "Ada L", "ada@x.com", "555"), updated);
        verify(conn).prepareStatement("UPDATE customer SET name = ?, email = ?, phone = ? WHERE customer_id = ?");
        verify(ps).setString(1, "Ada L");
        verify(ps).setString(2, "ada@x.com");
        verify(ps).setString(3, "555");
        verify(ps).setLong(4, 5L);
    }

    @Test
    void update_duplicateEmail_throwsDuplicateCustomer() throws Exception {
        when(ps.executeUpdate()).thenThrow(sqlError(MYSQL_DUPLICATE_KEY));

        DuplicateCustomerException e = assertThrows(DuplicateCustomerException.class,
            () -> repo.update(5L, "Ada", "taken@x.com", null));

        assertEquals("A customer with email 'taken@x.com' already exists.", e.getMessage());
    }

    @Test
    void update_unknownCustomer_throwsInvalidCustomer() throws Exception {
        when(ps.executeUpdate()).thenReturn(0);

        InvalidCustomerException e = assertThrows(InvalidCustomerException.class,
            () -> repo.update(5L, "Ada", "ada@x.com", null));

        assertEquals("No customer exists with id 5.", e.getMessage());
    }

    @Test
    void update_otherSqlError_isWrappedAsDataAccessException() throws Exception {
        SQLException cause = sqlError(1);
        when(ps.executeUpdate()).thenThrow(cause);

        DataAccessException e = assertThrows(DataAccessException.class,
            () -> repo.update(5L, "Ada", "ada@x.com", null));

        assertEquals("Update customer failed: db says no", e.getMessage());
        assertSame(cause, e.getCause());
    }
}
