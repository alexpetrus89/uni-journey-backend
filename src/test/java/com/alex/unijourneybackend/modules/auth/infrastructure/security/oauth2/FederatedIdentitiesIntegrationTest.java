package com.alex.unijourneybackend.modules.auth.infrastructure.security.oauth2;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.alex.unijourneybackend.modules.auth.infrastructure.security.oauth2.service.FederatedIdentities;

/** The provider's identifier opens the account, the address only the first time. Requires Docker. */
@Testcontainers
@JdbcTest(properties = {
    "spring.cloud.vault.enabled=false",
    "spring.config.on-not-found=ignore",
    "DB_URL=jdbc:postgresql://replaced-by-service-connection/unused",
    "spring.flyway.locations=classpath:db/migration,classpath:db/seed"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(FederatedIdentities.class)
class FederatedIdentitiesIntegrationTest {

    private static final String DAVE = "dave.gahan@unijourney.test";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7-alpine");

    @Autowired
    private FederatedIdentities identities;
    @Autowired
    private JdbcClient jdbc;

    @Test
    void theAddressLinksOnceThenTheIdentifierDecides() {
        assertThat(identities.usernameOf("google", "sub-1", "Dave.Gahan@unijourney.test")).contains(DAVE);
        // the same person, who has changed address at the provider
        assertThat(identities.usernameOf("google", "sub-1", "new.address@unijourney.test")).contains(DAVE);
        // somebody else, who now has the address
        assertThat(identities.usernameOf("google", "sub-2", DAVE)).isEmpty();
        // another provider has identifiers of its own
        assertThat(identities.usernameOf("github", "sub-2", DAVE)).contains(DAVE);
    }

    @Test
    void anUnknownAddressOrAClosedAccountOpensNothing() {
        assertThat(identities.usernameOf("google", "sub-3", "nobody@unijourney.test")).isEmpty();

        assertThat(identities.usernameOf("google", "sub-4", DAVE)).contains(DAVE);
        jdbc.sql("UPDATE auth.users SET deleted = true WHERE username = :name").param("name", DAVE).update();
        assertThat(identities.usernameOf("google", "sub-4", DAVE)).isEmpty();
    }
}
