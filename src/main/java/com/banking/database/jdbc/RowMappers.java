package com.banking.database.jdbc;

import com.banking.model.Account;
import com.banking.model.Customer;
import com.banking.model.Transaction;

/**
 * Row mappers for the application's tables; the only place column names are read from a ResultSet.
 *
 * <p>Each mapper expects every column of its table to be present, which is why the repositories
 * query with {@code SELECT *}. If a column is renamed in {@code schema.sql}, change it here.
 */
public final class RowMappers {
    private RowMappers() {
    }

    /** Maps the current row of a customer ResultSet to a new Customer. */
    public static final RowMapper<Customer> CUSTOMER = rs -> new Customer(
        rs.getLong("customer_id"),
        rs.getString("name"),
        rs.getString("email"),
        rs.getString("phone"));

    /** Maps the current row of an account ResultSet to the matching Account subtype. */
    public static final RowMapper<Account> ACCOUNT = rs -> Account.of(
        Account.AccountType.valueOf(rs.getString("account_type")),
        rs.getLong("account_id"),
        rs.getLong("account_number"),
        rs.getLong("customer_id"),
        rs.getBigDecimal("balance"),
        rs.getTimestamp("created_at").toInstant());

    /** Maps the current row of an account_transaction ResultSet to a new Transaction. */
    public static final RowMapper<Transaction> TRANSACTION = rs -> new Transaction(
        rs.getLong("transaction_id"),
        rs.getLong("account_id"),
        Transaction.TransactionType.valueOf(rs.getString("type")),
        rs.getBigDecimal("amount"),
        rs.getLong("transaction_reference"),
        rs.getTimestamp("created_at").toInstant());
}
