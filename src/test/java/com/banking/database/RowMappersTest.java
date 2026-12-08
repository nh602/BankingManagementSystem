package com.banking.database;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import com.banking.model.Account;
import com.banking.model.CurrentAccount;
import com.banking.model.Customer;
import com.banking.model.SavingsAccount;
import com.banking.support.JdbcMockTest;

class RowMappersTest extends JdbcMockTest {

    private static final Instant CREATED = Instant.parse("2026-01-01T00:00:00Z");

    @Test
    void customer_mapsAllColumns() throws SQLException {
        stubCustomerRow(5L, "Ada", "ada@x.com", "555");

        assertEquals(new Customer(5L, "Ada", "ada@x.com", "555"), RowMappers.CUSTOMER.mapRow(rs));
    }

    @Test
    void customer_nullableColumns_mapToNull() throws SQLException {
        stubCustomerRow(5L, "Ada", null, null);

        assertEquals(new Customer(5L, "Ada", null, null), RowMappers.CUSTOMER.mapRow(rs));
    }

    @Test
    void account_savingsRow_mapsToSavingsAccount() throws SQLException {
        stubAccountRow("SAVINGS", 1L, 1_234_567_890L, 7L, "150.00", CREATED);

        Account a = RowMappers.ACCOUNT.mapRow(rs);

        assertInstanceOf(SavingsAccount.class, a);
        assertEquals(1_234_567_890L, a.accountNumber());
        assertEquals(7L, a.customerId());
        assertEquals(new BigDecimal("150.00"), a.balance());
        assertEquals(CREATED, a.createdAt());
    }

    @Test
    void account_currentRow_mapsToCurrentAccount() throws SQLException {
        stubAccountRow("CURRENT", 2L, 1_234_567_891L, 7L, "20.00", CREATED);

        assertInstanceOf(CurrentAccount.class, RowMappers.ACCOUNT.mapRow(rs));
    }

    @Test
    void account_unknownType_throwsIllegalArgument() throws SQLException {
        stubAccountRow("BUSINESS", 2L, 1_234_567_891L, 7L, "20.00", CREATED);

        assertThrows(IllegalArgumentException.class, () -> RowMappers.ACCOUNT.mapRow(rs));
    }

    @Test
    void account_missingCreatedAt_failsRatherThanSilentlyMapping() throws SQLException {
        stubAccountRow("SAVINGS", 1L, 1_234_567_890L, 7L, "150.00", CREATED);
        Mockito.when(rs.getTimestamp("created_at")).thenReturn(null);

        assertThrows(NullPointerException.class, () -> RowMappers.ACCOUNT.mapRow(rs));
    }
}
