package com.banking.support;

import com.banking.database.connection.ConnectionProvider;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;


/**
 * Base class for tests that exercise JDBC code against mocked Connection / PreparedStatement /
 * ResultSet. All statements prepared on the connection return the single shared {@code ps}.
 */
@ExtendWith(MockitoExtension.class)
public abstract class JdbcMockTest {

    protected static final int MYSQL_DUPLICATE_KEY = 1062;
    protected static final int MYSQL_FOREIGN_KEY_FAIL = 1452;
    protected static final int MYSQL_REFERENCED_ROW = 1451;

    @Mock protected Connection conn;
    @Mock protected PreparedStatement ps;
    @Mock protected ResultSet rs;

    protected final ConnectionProvider connections = () -> conn;

    @BeforeEach
    void wireJdbc() throws SQLException {
        lenient().when(conn.prepareStatement(anyString())).thenReturn(ps);
        lenient().when(conn.prepareStatement(anyString(), anyInt())).thenReturn(ps);
        lenient().when(ps.executeQuery()).thenReturn(rs);
    }

    protected static SQLException sqlError(int vendorCode) {
        return new SQLException("db says no", "HY000", vendorCode);
    }

    /** Stubs the current row of {@code rs} as an account row. */
    protected void stubAccountRow(String type, long id, long number, long customerId, String balance,
            Instant created) throws SQLException {
        stubAccountRow(rs, type, id, number, customerId, balance, created);
    }

    /** Stubs the current row of a specific result set as an account row. */
    protected void stubAccountRow(ResultSet target, String type, long id, long number,
            long customerId, String balance, Instant created) throws SQLException {
        lenient().when(target.getString("account_type")).thenReturn(type);
        lenient().when(target.getLong("account_id")).thenReturn(id);
        lenient().when(target.getLong("account_number")).thenReturn(number);
        lenient().when(target.getLong("customer_id")).thenReturn(customerId);
        lenient().when(target.getBigDecimal("balance")).thenReturn(new BigDecimal(balance));
        lenient().when(target.getTimestamp("created_at")).thenReturn(Timestamp.from(created));
    }

    protected void stubCustomerRow(long id, String name, String email, String phone) throws SQLException {
        lenient().when(rs.getLong("customer_id")).thenReturn(id);
        lenient().when(rs.getString("name")).thenReturn(name);
        lenient().when(rs.getString("email")).thenReturn(email);
        lenient().when(rs.getString("phone")).thenReturn(phone);
    }
}
