package com.banking.database.connection;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class DBConnectionTest {
    private static final String VALID = "db.url=jdbc:test:bank\ndb.user=banker\ndb.password=secret\n";
    private static final String UNREADABLE =
            "Database configuration is missing or unreadable (db.properties)";

    @Test
    void missingResourceCanBeRetriedUntilAvailable() throws SQLException {
        AtomicReference<String> content = new AtomicReference<>();
        DBConnection.Configuration configuration = new DBConnection.Configuration(
                () -> content.get() == null ? null : stream(content.get()));

        assertEquals(UNREADABLE, assertThrows(SQLException.class, configuration::get).getMessage());
        assertEquals(UNREADABLE, assertThrows(SQLException.class, configuration::get).getMessage());
        content.set(VALID);
        assertEquals("jdbc:test:bank", configuration.get().url());
    }

    @Test
    void unreadableResourcePreservesCauseAndCanBeRetried() throws SQLException {
        IOException original = new IOException("read failed");
        AtomicInteger attempts = new AtomicInteger();
        DBConnection.Configuration configuration = new DBConnection.Configuration(() -> {
            if (attempts.getAndIncrement() > 0) {
                return stream(VALID);
            }
            return new InputStream() {
                @Override
                public int read() throws IOException {
                    throw original;
                }
            };
        });

        SQLException failure = assertThrows(SQLException.class, configuration::get);
        assertEquals(UNREADABLE, failure.getMessage());
        assertSame(original, failure.getCause());
        assertEquals("banker", configuration.get().user());
    }

    @ParameterizedTest
    @ValueSource(strings = {"db.url", "db.user", "db.password"})
    void missingOrBlankSettingsAreRejectedAndRetried(String key) throws Exception {
        Properties properties = new Properties();
        properties.load(stream(VALID));
        properties.remove(key);
        AtomicReference<String> content = new AtomicReference<>(serialize(properties));
        DBConnection.Configuration configuration = new DBConnection.Configuration(() -> stream(content.get()));

        assertEquals("Database setting '" + key + "' is not set",
                assertThrows(SQLException.class, configuration::get).getMessage());
        properties.setProperty(key, "   ");
        content.set(serialize(properties));
        assertEquals("Database setting '" + key + "' is not set",
                assertThrows(SQLException.class, configuration::get).getMessage());
        content.set(VALID);
        assertEquals("secret", configuration.get().password());
    }

    @Test
    void malformedPropertiesBecomeSqlException() {
        DBConnection.Configuration configuration = new DBConnection.Configuration(
                () -> stream("db.url=\\uZZZZ"));

        SQLException failure = assertThrows(SQLException.class, configuration::get);
        assertEquals(UNREADABLE, failure.getMessage());
        assertTrue(failure.getCause() instanceof IllegalArgumentException);
    }

    @Test
    void resourceAccessRuntimeExceptionBecomesSqlException() {
        SecurityException original = new SecurityException("access denied");
        DBConnection.Configuration configuration = new DBConnection.Configuration(() -> {
            throw original;
        });

        SQLException failure = assertThrows(SQLException.class, configuration::get);
        assertEquals(UNREADABLE, failure.getMessage());
        assertSame(original, failure.getCause());
    }

    @Test
    void successfulLoadIsLazyClosedAndCached() throws SQLException {
        AtomicInteger opens = new AtomicInteger();
        AtomicInteger closes = new AtomicInteger();
        DBConnection.Configuration configuration = new DBConnection.Configuration(() -> {
            opens.incrementAndGet();
            return new ByteArrayInputStream(VALID.getBytes(StandardCharsets.ISO_8859_1)) {
                @Override
                public void close() {
                    closes.incrementAndGet();
                }
            };
        });

        assertEquals(0, opens.get());
        DBConnection.Settings settings = configuration.get();
        assertEquals(new DBConnection.Settings("jdbc:test:bank", "banker", "secret"), settings);
        assertSame(settings, configuration.get());
        assertEquals(1, opens.get());
        assertEquals(1, closes.get());
    }

    @Test
    void closeFailureDoesNotCacheSettings() throws SQLException {
        IOException original = new IOException("close failed");
        AtomicInteger attempts = new AtomicInteger();
        DBConnection.Configuration configuration = new DBConnection.Configuration(() -> {
            if (attempts.getAndIncrement() > 0) {
                return stream(VALID);
            }
            return new ByteArrayInputStream(VALID.getBytes(StandardCharsets.ISO_8859_1)) {
                @Override
                public void close() throws IOException {
                    throw original;
                }
            };
        });

        assertSame(original, assertThrows(SQLException.class, configuration::get).getCause());
        assertEquals("banker", configuration.get().user());
        assertEquals(2, attempts.get());
    }

    private static InputStream stream(String content) {
        return new ByteArrayInputStream(content.getBytes(StandardCharsets.ISO_8859_1));
    }

    private static String serialize(Properties properties) throws IOException {
        java.io.StringWriter writer = new java.io.StringWriter();
        properties.store(writer, null);
        return writer.toString();
    }
}
