package com.alex.unijourneybackend.infrastructure.database.vault;

import java.sql.SQLException;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.vault.core.lease.SecretLeaseContainer;
import org.springframework.vault.core.lease.domain.RequestedSecret;
import org.springframework.vault.core.lease.event.SecretLeaseCreatedEvent;
import org.springframework.vault.core.lease.event.SecretLeaseEvent;
import org.springframework.vault.core.lease.event.SecretLeaseExpiredEvent;

import com.zaxxer.hikari.HikariDataSource;

/**
 * Keeps the Hikari pool on valid credentials when they come from the Vault database secrets
 * engine (short-lived PostgreSQL users with a lease).
 *
 * <p>Spring Cloud Vault requests database credentials as a <em>renewable</em> secret: the lease is
 * renewed while the app runs, but it is never rotated. Once it reaches the role's max TTL, or
 * Vault revokes it (e.g. the token that created it is gone), the user is dropped and the pool can
 * no longer open connections. This component then requests a <em>rotating</em> secret for the same
 * path (rotated automatically on every following expiry) and switches the pool to the new user
 * without restarting the application: new connections use the new credentials, existing ones are
 * replaced as soon as they are returned to the pool.
 */
@Component
public class VaultDatabaseCredentialsRotator implements InitializingBean {

    private static final Logger log = LoggerFactory.getLogger(VaultDatabaseCredentialsRotator.class);

    private final ObjectProvider<SecretLeaseContainer> leaseContainerProvider;
    private final DataSource dataSource;
    private final String credentialsPath;

    /** Guards against requesting more than one rotating secret for the initial renewable lease. */
    private final AtomicBoolean rotationRequested = new AtomicBoolean(false);

    public VaultDatabaseCredentialsRotator(
            ObjectProvider<SecretLeaseContainer> leaseContainerProvider,
            DataSource dataSource,
            @Value("${spring.cloud.vault.database.backend:database}/creds/${spring.cloud.vault.database.role:}")
            String credentialsPath) {
        this.leaseContainerProvider = leaseContainerProvider;
        this.dataSource = dataSource;
        this.credentialsPath = credentialsPath;
    }

    @Override
    public void afterPropertiesSet() {
        SecretLeaseContainer container = leaseContainerProvider.getIfAvailable();

        if (container == null || credentialsPath.endsWith("/creds/")) {
            log.info("Vault database credentials rotation disabled (no lease container or database role).");
            return;
        }

        container.addLeaseListener(event -> {
            if (isDatabaseCredentials(event)) {
                onLeaseEvent(container, event);
            }
        });

        container.addErrorListener((event, exception) -> {
            if (isDatabaseCredentials(event)) {
                log.warn("Vault lease error for {}: {}", credentialsPath, exception.getMessage());
                requestRotation(container, event);
            }
        });

        log.info("Vault database credentials rotation enabled for {}.", credentialsPath);
    }

    private boolean isDatabaseCredentials(SecretLeaseEvent event) {
        return credentialsPath.equals(event.getSource().getPath());
    }

    private void onLeaseEvent(SecretLeaseContainer container, SecretLeaseEvent event) {
        if (event instanceof SecretLeaseExpiredEvent) {
            log.info("Vault database credentials lease for {} expired.", credentialsPath);
            requestRotation(container, event);
            return;
        }

        // The very first (renewable) credentials are already the ones the pool was built with.
        if (event instanceof SecretLeaseCreatedEvent created
                && created.getSource().getMode() == RequestedSecret.Mode.ROTATE) {
            applyCredentials(created.getSecrets());
        }
    }

    /**
     * Only the initial renewable lease needs to be replaced explicitly: the rotating secret
     * requested here is rotated by the container itself on its own expiry.
     */
    private void requestRotation(SecretLeaseContainer container, SecretLeaseEvent event) {
        if (event.getSource().getMode() == RequestedSecret.Mode.RENEW
                && rotationRequested.compareAndSet(false, true)) {
            log.info("Requesting new Vault database credentials for {}.", credentialsPath);
            container.requestRotatingSecret(credentialsPath);
        }
    }

    private void applyCredentials(Map<String, Object> secrets) {
        Object username = secrets.get("username");
        Object password = secrets.get("password");

        if (username == null || password == null) {
            log.error("Vault database credentials for {} without username/password.", credentialsPath);
            return;
        }

        try {
            HikariDataSource hikari = dataSource.unwrap(HikariDataSource.class);
            hikari.getHikariConfigMXBean().setUsername(username.toString());
            hikari.getHikariConfigMXBean().setPassword(password.toString());
            hikari.getHikariPoolMXBean().softEvictConnections();
            log.info("Database connection pool switched to Vault user {}.", username);
        } catch (SQLException e) {
            log.error("DataSource is not a HikariDataSource: cannot apply rotated Vault credentials.", e);
        }
    }
}
