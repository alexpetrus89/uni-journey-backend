package com.alex.unijourneybackend.modules.user.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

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

import com.alex.unijourneybackend.modules.user.application.port.out.FailedLoginOutcome;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;

import jakarta.persistence.EntityManager;

/** Runs the atomic failed-login SQL against a real Postgres with the dev seed. Requires Docker. */
@Testcontainers
@DataJpaTest(properties = {
    "spring.cloud.vault.enabled=false",
    // application.properties imports Vault as mandatory config data: ignore it when Vault is off
    "spring.config.on-not-found=ignore",
    "DB_URL=jdbc:postgresql://replaced-by-service-connection/unused",
    "spring.flyway.locations=classpath:db/migration,classpath:db/seed"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class UserFailedLoginIntegrationTest {

    private static final String USERNAME = "stud.romano";
    private static final Instant NOW = Instant.parse("2026-12-02T10:00:00Z");

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16.15-alpine");

    @TestConfiguration
    static class AdapterConfig {
        @Bean
        UserPersistenceAdapter userPersistenceAdapter(UserJpaRepository repository) {
            return new UserPersistenceAdapter(repository, List.of());
        }
    }

    @Autowired
    private UserPersistenceAdapter adapter;

    @Autowired
    private EntityManager em;

    @Test
    void locksExactlyOnceWhenTheThresholdIsReached() {
        Optional<FailedLoginOutcome> first = adapter.recordFailedLogin(USERNAME, 3, NOW);
        Optional<FailedLoginOutcome> second = adapter.recordFailedLogin(USERNAME, 3, NOW);
        Optional<FailedLoginOutcome> third = adapter.recordFailedLogin(USERNAME, 3, NOW);
        Optional<FailedLoginOutcome> fourth = adapter.recordFailedLogin(USERNAME, 3, NOW);

        assertThat(first).hasValueSatisfying(o -> {
            assertThat(o.newlyLocked()).isFalse();
            assertThat(o.role()).isEqualTo(RoleType.STUDENT);
            assertThat(o.username()).isEqualTo(USERNAME);
        });
        assertThat(second).hasValueSatisfying(o -> assertThat(o.newlyLocked()).isFalse());
        assertThat(third).hasValueSatisfying(o -> assertThat(o.newlyLocked()).isTrue());
        assertThat(fourth).hasValueSatisfying(o -> assertThat(o.newlyLocked()).isFalse());
        assertThat(column("failed_login_attempts")).isEqualTo(4);
        assertThat(column("locked")).isEqualTo(true);
    }

    @Test
    void resetClearsTheCounterAndUnknownUsersAreIgnored() {
        adapter.recordFailedLogin(USERNAME, 5, NOW);

        adapter.resetFailedLogins(USERNAME);

        assertThat(column("failed_login_attempts")).isEqualTo(0);
        assertThat(adapter.recordFailedLogin("nobody@example.com", 5, NOW)).isEmpty();
    }

    private Object column(String name) {
        return em.createNativeQuery("""
                select c.%s from auth.credentials c join auth.users u on u.id = c.user_id where u.username = :u
                """.formatted(name))
            .setParameter("u", USERNAME)
            .getSingleResult();
    }
}
