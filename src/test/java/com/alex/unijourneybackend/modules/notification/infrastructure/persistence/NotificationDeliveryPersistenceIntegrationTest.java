package com.alex.unijourneybackend.modules.notification.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.alex.unijourneybackend.modules.notification.domain.model.NotificationDelivery;
import com.alex.unijourneybackend.modules.notification.domain.model.NotificationDeliveryAttempt;
import com.alex.unijourneybackend.modules.notification.domain.valueobject.NotificationDeliveryAttemptStatus;

import jakarta.persistence.EntityManager;

/** Delivery (with its HTML body) and attempt lifecycle on a real Postgres. Requires Docker. */
@Testcontainers
@DataJpaTest(properties = {
    "spring.cloud.vault.enabled=false",
    // application.properties imports Vault as mandatory config data: ignore it when Vault is off
    "spring.config.on-not-found=ignore",
    "DB_URL=jdbc:postgresql://replaced-by-service-connection/unused"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class NotificationDeliveryPersistenceIntegrationTest {

    private static final Instant NOW = Instant.parse("2026-12-10T09:00:00Z");

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16.15-alpine");

    @TestConfiguration
    static class AdapterConfig {
        @Bean
        NotificationDeliveryPersistenceAdapter deliveries(NotificationDeliveryJpaRepository repository) {
            return new NotificationDeliveryPersistenceAdapter(repository, new NotificationDeliveryPersistenceMapper());
        }

        @Bean
        NotificationDeliveryAttemptPersistenceAdapter attempts(NotificationDeliveryAttemptJpaRepository repository, EntityManager em) {
            return new NotificationDeliveryAttemptPersistenceAdapter(repository, new NotificationDeliveryAttemptPersistenceMapper(), em);
        }
    }

    @Autowired private NotificationDeliveryPersistenceAdapter deliveries;
    @Autowired private NotificationDeliveryAttemptPersistenceAdapter attempts;
    @Autowired private EntityManager em;

    private static NotificationDelivery email() {
        return NotificationDelivery.createEmail(UUID.randomUUID(), null, UUID.randomUUID(), null, "mario.rossi@example.com",
            "Subject", "Plain text", "<p>Html</p>", NOW, NOW);
    }

    @Test
    void theHtmlBodyIsStoredWithTheEmail() {
        NotificationDelivery saved = deliveries.saveIfNew(email()).orElseThrow();
        em.clear();

        NotificationDelivery read = deliveries.findById(saved.getId()).orElseThrow();
        assertThat(read.getMessage()).isEqualTo("Plain text");
        assertThat(read.getHtmlBody()).isEqualTo("<p>Html</p>");
    }

    /** Finalization loads the attempt and saves it again: that update must not try a second insert. */
    @Test
    void anAttemptIsInsertedThenUpdatedInTheSameTransaction() {
        NotificationDelivery delivery = deliveries.saveIfNew(email()).orElseThrow();
        NotificationDeliveryAttempt attempt = attempts.save(NotificationDeliveryAttempt.start(UUID.randomUUID(), delivery.getId(), 1, NOW));

        NotificationDeliveryAttempt loaded = attempts.findById(attempt.getId()).orElseThrow();
        loaded.completeSuccessfully(NOW.plusSeconds(1), null);
        attempts.save(loaded);
        em.clear();

        assertThat(attempts.findById(attempt.getId()).orElseThrow().getStatus())
            .isEqualTo(NotificationDeliveryAttemptStatus.SUCCEEDED);
    }
}
