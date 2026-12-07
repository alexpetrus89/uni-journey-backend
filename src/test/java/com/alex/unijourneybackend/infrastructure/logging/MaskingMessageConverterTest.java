package com.alex.unijourneybackend.infrastructure.logging;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URL;

import org.junit.jupiter.api.Test;

import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.joran.JoranConfigurator;
import ch.qos.logback.core.status.Status;

class MaskingMessageConverterTest {

    @Test
    void emailsKeepTheirFirstLetterAndDomain() {
        assertThat(MaskingMessageConverter.mask("Login failed for mario.rossi@example.com from 10.0.0.1"))
            .isEqualTo("Login failed for m***@example.com from 10.0.0.1");
    }

    @Test
    void taxCodesAreHidden() {
        assertThat(MaskingMessageConverter.mask("Duplicate tax code RSSMRA80E15H501Z"))
            .isEqualTo("Duplicate tax code [tax code]");
    }

    @Test
    void otherTextIsUntouched() {
        assertThat(MaskingMessageConverter.mask("Purged 12 sent outbox messages")).isEqualTo("Purged 12 sent outbox messages");
    }

    /** The production logback-spring.xml is not used by tests (logback-test.xml is): parse it here. */
    @Test
    void theProductionLogbackConfigurationLoadsWithoutErrors() throws Exception {
        LoggerContext context = new LoggerContext();
        JoranConfigurator configurator = new JoranConfigurator();
        configurator.setContext(context);
        URL config = getClass().getResource("/logback-spring.xml");
        configurator.doConfigure(config);

        assertThat(context.getStatusManager().getCopyOfStatusList())
            .filteredOn(status -> status.getLevel() == Status.ERROR)
            .isEmpty();
        context.stop();
    }
}
