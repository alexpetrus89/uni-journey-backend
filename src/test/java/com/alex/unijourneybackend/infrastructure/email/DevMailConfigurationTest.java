package com.alex.unijourneybackend.infrastructure.email;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

import org.junit.jupiter.api.Test;

/** The "dev" profile sends every e-mail to the local Mailpit, never to the real SMTP account. */
class DevMailConfigurationTest {

    @Test
    void devProfileSendsToMailpitWithoutAuthentication() throws IOException {
        Properties dev = load("application-dev.properties");

        assertThat(dev.getProperty("spring.mail.host")).isEqualTo("${MAIL_HOST:localhost}");
        assertThat(dev.getProperty("spring.mail.port")).isEqualTo("${MAIL_PORT:1025}");
        assertThat(dev.getProperty("spring.mail.properties.mail.smtp.auth")).isEqualTo("false");
        assertThat(dev.getProperty("spring.mail.properties.mail.smtp.starttls.required")).isEqualTo("false");
    }

    @Test
    void defaultProfileKeepsTheRealSmtpServer() throws IOException {
        assertThat(load("application.properties").getProperty("spring.mail.host")).isEqualTo("smtp.gmail.com");
    }

    private static Properties load(String name) throws IOException {
        Properties properties = new Properties();
        try (InputStream in = DevMailConfigurationTest.class.getClassLoader().getResourceAsStream(name)) {
            assertThat(in).as(name).isNotNull();
            properties.load(in);
        }
        return properties;
    }
}
