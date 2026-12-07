package com.alex.unijourneybackend.modules.notification.infrastructure.scheduling;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;

/**
 * Deliveries keep a copy of the message and the recipient's e-mail: finished ones (ACCEPTED,
 * SKIPPED, FAILED) are deleted after {@code app.privacy.notification-delivery-retention} (30 days);
 * their attempts go with them (ON DELETE CASCADE). The notifications themselves expire on their own.
 */
@Component
public class NotificationDeliveryRetentionScheduler {

    private static final Logger log = LoggerFactory.getLogger(NotificationDeliveryRetentionScheduler.class);

    private final NamedParameterJdbcTemplate jdbc;
    private final Duration retention;

    public NotificationDeliveryRetentionScheduler(
        NamedParameterJdbcTemplate jdbc,
        @Value("${app.privacy.notification-delivery-retention:P30D}") Duration retention
    ) {
        this.jdbc = jdbc;
        this.retention = retention;
    }

    @Scheduled(cron = "${app.privacy.cron:0 45 3 * * ?}")
    @SchedulerLock(name = "notification-delivery-retention", lockAtLeastFor = "PT1M")
    @Transactional
    public void purge() {
        int deleted = jdbc.update("""
            DELETE FROM communication.notification_delivery
            WHERE status IN ('ACCEPTED', 'SKIPPED', 'FAILED') AND created_at < :cutoff
            """, new MapSqlParameterSource("cutoff", Timestamp.from(Clock.systemUTC().instant().minus(retention))));
        if (deleted > 0) log.info("Deleted {} finished notification deliveries older than {} days", deleted, retention.toDays());
    }
}
