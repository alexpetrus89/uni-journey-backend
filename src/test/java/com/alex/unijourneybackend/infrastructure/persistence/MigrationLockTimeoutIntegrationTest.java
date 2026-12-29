package com.alex.unijourneybackend.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * A migration that finds its table in use gives up soon ({@code db/migration/beforeEachMigrate.sql}) instead of
 * blocking everybody behind it, leaves nothing half done and goes through at the next attempt. Requires Docker.
 */
@Testcontainers
class MigrationLockTimeoutIntegrationTest {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7-alpine");

    @TempDir
    private Path release;

    @Test
    void givesUpWhileTheTableIsInUseAndSucceedsAfterwards() throws Exception {
        migrate("classpath:db/migration");
        Files.writeString(release.resolve("V9000__new_column.sql"),
            "alter table people.students add column nickname varchar(50);");

        try (Connection request = connect(); Statement statement = request.createStatement()) {
            request.setAutoCommit(false);
            statement.execute("select count(*) from people.students");   // a transaction still open on the table

            Instant start = Instant.now();
            assertThatThrownBy(() -> migrate("classpath:db/migration", "filesystem:" + release))
                .hasStackTraceContaining("lock timeout");
            assertThat(Duration.between(start, Instant.now())).isLessThan(Duration.ofSeconds(20));
            request.rollback();
        }

        assertThat(migrate("classpath:db/migration", "filesystem:" + release)).isEqualTo(1);
    }

    private static int migrate(String... locations) {
        return Flyway.configure()
            .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
            .locations(locations)
            .load().migrate().migrationsExecuted;
    }

    private static Connection connect() throws SQLException {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }
}
