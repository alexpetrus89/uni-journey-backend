package com.alex.unijourneybackend.modules.password.infrastructure.scheduling;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDateTime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;

/** Password reset tokens expired (or used) for more than 30 days are deleted. */
@Component
public class PasswordResetTokenRetentionScheduler {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetTokenRetentionScheduler.class);

    private final NamedParameterJdbcTemplate jdbc;
    private final Duration retention;

    public PasswordResetTokenRetentionScheduler(
        NamedParameterJdbcTemplate jdbc,
        @Value("${app.privacy.password-reset-token-retention:P30D}") Duration retention
    ) {
        this.jdbc = jdbc;
        this.retention = retention;
    }

    @Scheduled(cron = "${app.privacy.cron:0 45 3 * * ?}")
    @SchedulerLock(name = "password-reset-token-retention", lockAtLeastFor = "PT1M")
    @Transactional
    public void purge() {
        // expiry_date is a local timestamp (timestamp without time zone), as written by the module
        int deleted = jdbc.update("DELETE FROM auth.password_reset_tokens WHERE expiry_date < :cutoff",
            new MapSqlParameterSource("cutoff", Timestamp.valueOf(LocalDateTime.now().minus(retention))));
        if (deleted > 0) log.info("Deleted {} password reset tokens expired more than {} days ago", deleted, retention.toDays());
    }
}
