package com.banking.database;

import com.banking.model.Account;
import com.banking.model.Customer;

/** Row mappers for the application's tables; keeps column names in one place. */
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
}
