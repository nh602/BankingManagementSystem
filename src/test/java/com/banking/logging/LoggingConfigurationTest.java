package com.banking.logging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.joran.JoranConfigurator;
import ch.qos.logback.classic.util.LogbackMDCAdapter;
import ch.qos.logback.core.rolling.RollingFileAppender;

class LoggingConfigurationTest {
    @TempDir
    Path logDirectory;

    @Test
    void productionConfiguration_keepsDiagnosticsAndStackTracesOffTheTerminal() throws Exception {
        String configuration;
        try (var resource = getClass().getResourceAsStream("/logback.xml")) {
            configuration = new String(resource.readAllBytes(), StandardCharsets.UTF_8);
        }
        // Redirect only the log directory; exercise the production appenders and levels.
        configuration = configuration.replace("value=\"logs\"", "value=\""
            + logDirectory.toString().replace("&", "&amp;").replace("\"", "&quot;") + "\"");

        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        LoggerContext context = new LoggerContext();
        context.setMDCAdapter(new LogbackMDCAdapter());
        try (PrintStream capturedOut = new PrintStream(stdout);
             PrintStream capturedErr = new PrintStream(stderr)) {
            System.setOut(capturedOut);
            System.setErr(capturedErr);
            JoranConfigurator configurator = new JoranConfigurator();
            configurator.setContext(context);
            configurator.doConfigure(new ByteArrayInputStream(configuration.getBytes(StandardCharsets.UTF_8)));

            Logger root = context.getLogger(Logger.ROOT_LOGGER_NAME);
            assertEquals(Level.INFO, root.getLevel());
            var appenders = root.iteratorForAppenders();
            assertTrue(appenders.hasNext());
            var appender = appenders.next();
            assertTrue(appender instanceof RollingFileAppender);
            assertEquals("FILE", appender.getName());
            assertFalse(appenders.hasNext());

            Logger logger = context.getLogger("com.banking.database.jdbc.Jdbc");
            logger.debug("debug detail");
            logger.info("normal operation");
            logger.warn("database warning");
            logger.error("database unavailable", new IllegalStateException("connection refused"));
        } finally {
            context.stop();
            System.setOut(originalOut);
            System.setErr(originalErr);
        }

        assertEquals("", stdout.toString(StandardCharsets.UTF_8));
        assertEquals("", stderr.toString(StandardCharsets.UTF_8));
        String log = Files.readString(logDirectory.resolve("banking.log"));
        assertTrue(log.contains("normal operation"));
        assertTrue(log.contains("database warning"));
        assertTrue(log.contains("database unavailable"));
        assertTrue(log.contains("java.lang.IllegalStateException: connection refused"));
        assertTrue(log.contains("\tat com.banking.logging.LoggingConfigurationTest."));
        assertFalse(log.contains("debug detail"));
    }
}
