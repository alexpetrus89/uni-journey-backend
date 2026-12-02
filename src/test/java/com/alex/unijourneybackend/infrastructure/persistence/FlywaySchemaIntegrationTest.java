package com.alex.unijourneybackend.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import jakarta.persistence.EntityManager;

/**
 * Migrates an empty Postgres with Flyway (schema + dev seed) and starts Hibernate with
 * {@code ddl-auto=validate}: if a JPA entity and the migrated schema diverge, the context does not
 * start and the test fails. Requires Docker.
 */
@Testcontainers
@DataJpaTest(properties = {
    "spring.cloud.vault.enabled=false",
    // application.properties imports Vault as mandatory config data: ignore it when Vault is off
    "spring.config.on-not-found=ignore",
    "DB_URL=jdbc:postgresql://replaced-by-service-connection/unused",
    "spring.flyway.locations=classpath:db/migration,classpath:db/seed",
    "spring.jpa.hibernate.ddl-auto=validate"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class FlywaySchemaIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16.15-alpine");

    @Autowired
    private EntityManager em;

    @Test
    void migrationsApplyInOrderAndMatchTheJpaMapping() {
        Number failed = (Number) em
            .createNativeQuery("select count(*) from flyway_schema_history where success = false")
            .getSingleResult();

        assertThat(failed.longValue()).isZero();
    }

    @Test
    void devSeedPopulatesTheWholeChain() {
        assertThat(count("academic.degree_courses")).isPositive();
        assertThat(count("academic.courses")).isPositive();
        assertThat(count("study.study_plan_courses")).isPositive();
        assertThat(count("people.students")).isPositive();
        assertThat(count("academic.examination_appeals")).isPositive();
    }

    private long count(String table) {
        return ((Number) em.createNativeQuery("select count(*) from " + table).getSingleResult()).longValue();
    }
}
