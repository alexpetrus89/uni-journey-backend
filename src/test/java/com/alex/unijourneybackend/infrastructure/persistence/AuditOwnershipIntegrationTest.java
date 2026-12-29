package com.alex.unijourneybackend.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

import com.alex.unijourneybackend.common.application.audit.AuditOutcome;
import com.alex.unijourneybackend.common.application.audit.AuditRecord;
import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.modules.audit.infrastructure.persistence.JdbcAuditEventRepository;

import tools.jackson.databind.ObjectMapper;

/**
 * With the credentials of the backend, the audit trail can only grow: a Postgres prepared by the real
 * docker/postgres/init scripts, and a user made with the statements Vault uses
 * (docker/vault/database/uni-journey-backend-role.json), who runs the migrations as the backend does.
 * Requires Docker.
 */
@Testcontainers
class AuditOwnershipIntegrationTest {

    private static final String BACKEND = "v-backend";
    private static final String[] INIT = { "01-vault-database-roles.sql", "02-audit-owner.sql" };

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7-alpine");

    private String database;

    /** A database for each test; roles belong to the whole server and stay. */
    @BeforeEach
    void newDatabase() throws Exception {
        database = "db_" + System.nanoTime();
        for (String script : INIT)
            POSTGRES.copyFileToContainer(MountableFile.forHostPath("docker/postgres/init/" + script), "/tmp/" + script);
        asSuperuser(POSTGRES.getDatabaseName(), "CREATE DATABASE " + database);
    }

    @Test
    void aNewDatabaseIsProtectedByTheMigrations() throws Exception {
        runInitScripts();
        createBackendUser();
        migrate();

        assertAppendOnly();
    }

    /** The database of an installation older than V28: the scripts reach it after the migrations. */
    @Test
    void anExistingDatabaseIsProtectedWhenTheScriptArrivesLater() throws Exception {
        runScript(INIT[0]);
        createBackendUser();
        migrate();
        runScript(INIT[1]);

        assertAppendOnly();
    }

    /** start.ps1 and setup-database-engine.ps1 apply the scripts again and again. */
    @Test
    void theScriptsCanRunAgainWithoutGivingTheTrailBack() throws Exception {
        runInitScripts();
        createBackendUser();
        migrate();
        runInitScripts();

        assertAppendOnly();
        asSuperuser(database, "GRANT ALL ON audit.audit_event TO uni_journey_owner");
        runScript(INIT[1]);
        assertAppendOnly();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "SET ROLE uni_journey_audit",
        "GRANT uni_journey_audit TO uni_journey_owner",
        "CREATE OR REPLACE FUNCTION audit.protect_audit_event() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN RETURN OLD; END'",
        "CREATE OR REPLACE FUNCTION db_admin.seal_audit() RETURNS void LANGUAGE sql AS 'SELECT 1'",
        "CREATE TABLE audit.shadow (id int)",
        "ALTER SCHEMA audit RENAME TO old_audit",
        "DROP SCHEMA audit CASCADE",
        "ALTER TABLE audit.audit_event OWNER TO uni_journey_owner",
        "CREATE RULE lost AS ON INSERT TO audit.audit_event DO INSTEAD NOTHING"
    })
    void theBackendCannotTakeTheRightsBack(String sql) throws Exception {
        runInitScripts();
        createBackendUser();
        migrate();

        assertRefused(sql);
    }

    private void assertAppendOnly() throws SQLException {
        JdbcAuditEventRepository repository = repository();
        Instant now = Instant.now();
        repository.append(record(now));
        repository.append(record(now.minus(Duration.ofDays(200))));
        repository.append(record(now.minus(Duration.ofDays(800))));

        for (String sql : new String[] {
            "UPDATE audit.audit_event SET actor = 'someone else'",
            "DELETE FROM audit.audit_event",
            "TRUNCATE audit.audit_event",
            "DROP TABLE audit.audit_event",
            "ALTER TABLE audit.audit_event DISABLE TRIGGER ALL"
        }) assertRefused(sql);

        // a wrong retention cannot reach the last year
        assertThat(repository.deleteOlderThan(now.plus(Duration.ofDays(1)))).isEqualTo(1);
        assertThat(repository.deleteOlderThan(now.plus(Duration.ofDays(1)))).isZero();
        asSuperuser(database, "ALTER TABLE audit.audit_event DISABLE TRIGGER ALL", "DELETE FROM audit.audit_event",
            "ALTER TABLE audit.audit_event ENABLE TRIGGER ALL");
    }

    private void assertRefused(String sql) {
        assertThatThrownBy(() -> execute(BACKEND, BACKEND, database, sql))
            .as(sql)
            .isInstanceOfSatisfying(SQLException.class, ex -> assertThat(ex.getSQLState()).isEqualTo("42501"));
    }

    private JdbcAuditEventRepository repository() {
        DriverManagerDataSource backend = new DriverManagerDataSource(url(database), BACKEND, BACKEND);
        return new JdbcAuditEventRepository(new NamedParameterJdbcTemplate(backend), new ObjectMapper());
    }

    private static AuditRecord record(Instant when) {
        return new AuditRecord(when, "ops.admin@unijourney.test", "ADMIN", "SIGN_IN", new AuditTarget("ACCOUNT", "x"),
            AuditOutcome.SUCCESS, null, null, Map.of());
    }

    private void migrate() {
        Flyway.configure().dataSource(url(database), BACKEND, BACKEND).locations("classpath:db/migration").load().migrate();
    }

    /** The statements of docker/vault/database/uni-journey-backend-role.json. */
    private void createBackendUser() throws SQLException {
        asSuperuser(database,
            "DROP ROLE IF EXISTS \"" + BACKEND + "\"",
            "CREATE ROLE \"" + BACKEND + "\" WITH LOGIN PASSWORD '" + BACKEND + "' IN ROLE uni_journey_owner",
            "ALTER ROLE \"" + BACKEND + "\" SET role TO uni_journey_owner");
    }

    private void runInitScripts() throws Exception {
        for (String script : INIT) runScript(script);
    }

    private void runScript(String script) throws Exception {
        ExecResult result = POSTGRES.execInContainer("psql", "-q", "-v", "ON_ERROR_STOP=1", "-U", POSTGRES.getUsername(),
            "-d", database, "-f", "/tmp/" + script);
        assertThat(result.getExitCode()).as(result.getStderr()).isZero();
    }

    private static void asSuperuser(String database, String... statements) throws SQLException {
        execute(POSTGRES.getUsername(), POSTGRES.getPassword(), database, statements);
    }

    private static void execute(String user, String password, String database, String... statements) throws SQLException {
        try (Connection connection = DriverManager.getConnection(url(database), user, password);
             Statement statement = connection.createStatement()) {
            for (String sql : statements) statement.execute(sql);
        }
    }

    private static String url(String database) {
        return "jdbc:postgresql://" + POSTGRES.getHost() + ":" + POSTGRES.getMappedPort(PostgreSQLContainer.POSTGRESQL_PORT) + "/" + database;
    }
}
