package com.banking.repository;

import com.banking.database.connection.ConnectionProvider;
import com.banking.database.jdbc.Jdbc;
import com.banking.database.jdbc.RowMappers;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.banking.exception.DuplicateCustomerException;
import com.banking.exception.DataAccessException;
import com.banking.exception.InvalidCustomerException;
import com.banking.model.Customer;

/**
 * JDBC access to the {@code customer} table.
 *
 * <p>Database constraint errors are translated into domain exceptions here: a duplicate email
 * becomes {@link DuplicateCustomerException}, a missing id becomes {@link InvalidCustomerException},
 * and anything else becomes {@link DataAccessException}.
 */
public class CustomerRepository {
    private static final Logger log = LoggerFactory.getLogger(CustomerRepository.class);

    private final ConnectionProvider connections;

    public CustomerRepository(ConnectionProvider connections) {
        this.connections = connections;
    }

    /**
     * Inserts a customer and reads it back using the database-generated id.
     *
     * @return the stored customer
     * @throws DuplicateCustomerException if the email is already registered
     * @throws DataAccessException if the insert fails or no id is returned
     */
    public Customer create(String name, String email, String phone) {
        final String sql = "INSERT INTO customer (name, email, phone) VALUES (?, ?, ?);";

        try (Connection conn = connections.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, name);
            ps.setString(2, email);
            ps.setString(3, phone);

            if (ps.executeUpdate() < 1) {
                throw new DataAccessException("Create customer failed: no row was inserted");
            }

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    long id = keys.getLong(1);
                    log.info("Created customer {}", id);
                    return findById(id);
                }
                throw new DataAccessException("Create customer failed: no generated key returned");
            }
        } catch (SQLException e) {
            if (Jdbc.isDuplicateKey(e)) {
                log.warn("Create customer rejected: duplicate email");
                throw duplicateEmail(email, e);
            }
            throw Jdbc.translate(e, "Create customer failed");
        }
    }

    /**
     * @throws InvalidCustomerException if the customer does not exist, or still has accounts
     */
    public void delete(long customerId) {
        final String sql = "DELETE FROM customer WHERE customer_id = ?";

        try {
            if (Jdbc.executeUpdate(connections, sql, ps -> ps.setLong(1, customerId)) == 0) {
                throw InvalidCustomerException.noSuchCustomer(customerId);
            }
        } catch (SQLException e) {
            if (Jdbc.isReferencedRowViolation(e)) {
                throw new InvalidCustomerException(
                    "Customer %d still has accounts; delete them first.".formatted(customerId), e);
            }
            throw Jdbc.translate(e, "Delete customer failed");
        }
    }

    /**
     * Replaces the customer's name, email and phone.
     *
     * @return the customer as stored after the update
     * @throws InvalidCustomerException if the customer does not exist
     * @throws DuplicateCustomerException if the email belongs to another customer
     */
    public Customer update(long customerId, String name, String email, String phone) {
        final String sql = "UPDATE customer SET name = ?, email = ?, phone = ? WHERE customer_id = ?";

        try {
            int updated = Jdbc.executeUpdate(connections, sql, ps -> {
                ps.setString(1, name);
                ps.setString(2, email);
                ps.setString(3, phone);
                ps.setLong(4, customerId);
            });
            if (updated == 0) {
                throw InvalidCustomerException.noSuchCustomer(customerId);
            }
        } catch (SQLException e) {
            if (Jdbc.isDuplicateKey(e)) {
                throw duplicateEmail(email, e);
            }
            throw Jdbc.translate(e, "Update customer failed");
        }
        return findById(customerId);
    }

    private static DuplicateCustomerException duplicateEmail(String email, SQLException cause) {
        return new DuplicateCustomerException(
            "A customer with email '%s' already exists.".formatted(email), cause);
    }

    /** @return every customer; empty if there are none */
    public List<Customer> findAll() {
        final String sql = "SELECT * FROM customer";

        return Jdbc.queryList(connections, sql, RowMappers.CUSTOMER, "findAll Customers lookup failed.");
    }

    /**
     * @throws InvalidCustomerException if the customer does not exist
     */
    public Customer findById(long customerId) {
        final String sql = "SELECT * FROM customer WHERE customer_id = ?";

        Customer customer = Jdbc.queryOne(connections, sql, ps -> ps.setLong(1, customerId), RowMappers.CUSTOMER,
            "Customer lookup failed");
        if (customer == null) {
            throw InvalidCustomerException.noSuchCustomer(customerId);
        }
        return customer;
    }
}
