package com.alex.unijourneybackend.infrastructure.logging;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.joran.JoranConfigurator;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.LoggingEvent;
import ch.qos.logback.classic.util.LogbackMDCAdapter;
import ch.qos.logback.core.OutputStreamAppender;
import ch.qos.logback.core.status.Status;

class MaskingMessageConverterTest {

    @Test
    void emailsKeepTheirFirstLetterAndDomain() {
        assertThat(LogText.sanitize("Login failed for mario.rossi@example.com from 10.0.0.1"))
            .isEqualTo("Login failed for m***@example.com from 10.0.0.1");
    }

    @Test
    void taxCodesAreHidden() {
        assertThat(LogText.sanitize("Duplicate tax code RSSMRA80E15H501Z"))
            .isEqualTo("Duplicate tax code [tax code]");
    }

    @Test
    void otherTextIsUntouched() {
        assertThat(LogText.sanitize("Purged 12 sent outbox messages")).isEqualTo("Purged 12 sent outbox messages");
    }

    @Test
    void aLineBreakCannotStartAForgedEntry() {
        String forged = "2026-12-28 10:00:00.000 [main] [] INFO  security - admin signed in";
        for (String lineBreak : List.of("\n", "\r\n", "\r", "\u2028"))
            assertThat(LogText.sanitize("GET /x" + lineBreak + forged)).isEqualTo("GET /x\n  | " + forged);
    }

    @Test
    void terminalEscapeSequencesAreNeutralized() {
        assertThat(LogText.sanitize("a\u001b[2Jb")).isEqualTo("a?[2Jb");
    }

    /** Through the pattern of logback-spring.xml: message and exception message, once each. */
    @Test
    void theProductionPatternKeepsTheStackTraceAndForgesNothing() throws Exception {
        LoggerContext context = productionContext();
        try {
            var appender = (OutputStreamAppender<ILoggingEvent>) context.getLogger(Logger.ROOT_LOGGER_NAME).getAppender("CONSOLE");
            Exception failure = new IllegalStateException("bad\n2026-12-28 forged by mario.rossi@example.com", new RuntimeException("root cause"));
            String text = new String(appender.getEncoder().encode(new LoggingEvent(
                "test", context.getLogger("test"), Level.ERROR, "failed\n2026-12-28 forged", failure, null)), StandardCharsets.UTF_8);

            assertThat(text)
                .contains("failed\n  | 2026-12-28 forged")
                .contains("bad\n  | 2026-12-28 forged by m***@example.com")
                .contains("\tat " + getClass().getName())
                .containsOnlyOnce("Caused by: java.lang.RuntimeException: root cause");
            assertThat(text.lines().skip(1)).noneMatch(line -> line.startsWith("2026-"));
        } finally {
            context.stop();
        }
    }

    @Test
    void foreignDocumentsAreMaskedToo() {
        assertThat(LogText.sanitize("taken: PASSPORT NL NX4K7P2R1, NATIONAL_ID DE L01X00T47.")).isEqualTo("taken: [document], [document].");
    }

    /** The production logback-spring.xml is not used by tests (logback-test.xml is): parse it here. */
    @Test
    void theProductionLogbackConfigurationLoadsWithoutErrors() throws Exception {
        LoggerContext context = productionContext();

        assertThat(context.getStatusManager().getCopyOfStatusList())
            .filteredOn(status -> status.getLevel() == Status.ERROR)
            .isEmpty();
        context.stop();
    }

    private LoggerContext productionContext() throws Exception {
        LoggerContext context = new LoggerContext();
        context.setMDCAdapter(new LogbackMDCAdapter());
        context.putProperty("LOG_DIR", "target/test-logs");
        JoranConfigurator configurator = new JoranConfigurator();
        configurator.setContext(context);
        URL config = getClass().getResource("/logback-spring.xml");
        configurator.doConfigure(config);
        return context;
    }
}
