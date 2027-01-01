package com.alex.unijourneybackend.modules.user.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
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
import com.alex.unijourneybackend.modules.user.domain.model.SignInPause;
import com.alex.unijourneybackend.modules.user.domain.valueobject.Address;
import com.alex.unijourneybackend.modules.user.domain.valueobject.PersonalId;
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
    private static final Instant NOW = Instant.now().truncatedTo(ChronoUnit.SECONDS);

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7-alpine");

    @TestConfiguration
    static class AdapterConfig {
        @Bean
        UserPersistenceAdapter userPersistenceAdapter(UserJpaRepository repository) {
            return new UserPersistenceAdapter(repository, new UserMapperImpl());
        }
    }

    @Autowired
    private UserPersistenceAdapter adapter;

    @Autowired
    private EntityManager em;

    @Test
    void theFifthFailureStartsAPauseInWhichNothingIsCounted() {
        for (int i = 1; i < SignInPause.THRESHOLD; i++) assertThat(fail(NOW)).isEqualTo(i);
        assertThat(column("locked_until")).isNull();

        Optional<FailedLoginOutcome> fifth = adapter.recordFailedLogin(USERNAME, NOW, SignInPause::endOf);

        assertThat(fifth).hasValueSatisfying(o -> {
            assertThat(o.failures()).isEqualTo(SignInPause.THRESHOLD);
            assertThat(o.role()).isEqualTo(RoleType.STUDENT);
            assertThat(o.username()).isEqualTo(USERNAME);
        });
        assertThat(column("locked_until")).isEqualTo(NOW.plusSeconds(60));
        assertThat(adapter.recordFailedLogin(USERNAME, NOW.plusSeconds(59), SignInPause::endOf)).isEmpty();
        assertThat(column("failed_login_attempts")).isEqualTo(5);

        // over by itself: the next failure starts a longer one
        assertThat(fail(NOW.plusSeconds(60))).isEqualTo(6);
        assertThat(column("locked_until")).isEqualTo(NOW.plusSeconds(180));
    }

    /** Sanne de Vries (V1029): the seed and the application must agree on the placeholder. */
    @Test
    void whoHasNoTaxCodeIsFoundByTheirDocument() {
        PersonalId passport = PersonalId.parse("passport nl NX4K7P2R1");

        assertThat(adapter.existsByPersonalId(passport)).isTrue();
        assertThat(adapter.existsByPersonalId(PersonalId.parse("PASSPORT BE NX4K7P2R1"))).isFalse();
        assertThat(adapter.findByPersonalId(passport)).hasValueSatisfying(user -> {
            assertThat(user.getPersonalId()).isEqualTo(passport);
            assertThat(user.getAddress().zipCode()).isEqualTo("3511 AW");
            user.updateContactDetails(new Address("Via Amendola 126", "Bari", "IT", "70126"), user.getPhoneNumber());
            adapter.save(user);
        });
        em.clear();
        assertThat(adapter.findByPersonalId(passport)).hasValueSatisfying(user -> assertThat(user.getAddress().zipCode()).isEqualTo("70126"));
    }

    @Test
    void onlyAccountsInAPauseNowAreListed() {
        for (int i = 0; i < SignInPause.THRESHOLD; i++) fail(NOW.minus(1, ChronoUnit.HOURS));
        assertThat(adapter.findLockedIds()).isEmpty();
        assertThat(adapter.findByUsername(USERNAME)).hasValueSatisfying(user -> assertThat(user.isLocked()).isFalse());

        fail(NOW);
        em.clear();

        assertThat(adapter.findLockedIds()).hasSize(1);
        assertThat(adapter.findByUsername(USERNAME)).hasValueSatisfying(user -> {
            assertThat(user.isLocked()).isTrue();
            assertThat(user.getLockedUntil()).isEqualTo(NOW.plusSeconds(120));
        });
    }

    private int fail(Instant at) {
        return adapter.recordFailedLogin(USERNAME, at, SignInPause::endOf).orElseThrow().failures();
    }

    @Test
    void resetClearsTheCounterAndUnknownUsersAreIgnored() {
        adapter.recordFailedLogin(USERNAME, NOW, SignInPause::endOf);

        adapter.resetFailedLogins(USERNAME);

        assertThat(column("failed_login_attempts")).isEqualTo(0);
        assertThat(adapter.recordFailedLogin("nobody@example.com", NOW, SignInPause::endOf)).isEmpty();
    }

    private Object column(String name) {
        return em.createNativeQuery("""
                select c.%s from auth.credentials c join auth.users u on u.id = c.user_id where u.username = :u
                """.formatted(name))
            .setParameter("u", USERNAME)
            .getSingleResult();
    }
}
