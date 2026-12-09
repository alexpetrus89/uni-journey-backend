package com.alex.unijourneybackend.infrastructure.events.inbox;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;

/**
 * The inbox remembers consumed events to drop redeliveries. Kafka keeps records for 7 days, so
 * entries older than {@code app.events.inbox-retention} (30 days) can no longer be redelivered.
 */
@Component
public class InboxRetentionScheduler {

    private static final Logger log = LoggerFactory.getLogger(InboxRetentionScheduler.class);

    private final JdbcTemplate jdbc;
    private final Duration retention;

    public InboxRetentionScheduler(JdbcTemplate jdbc, @Value("${app.events.inbox-retention:P30D}") Duration retention) {
        this.jdbc = jdbc;
        this.retention = retention;
    }

    @Scheduled(cron = "0 0 4 * * ?")
    @SchedulerLock(name = "inbox-retention", lockAtLeastFor = "PT1M")
    public void purge() {
        int deleted = jdbc.update("DELETE FROM events.consumed_event WHERE consumed_at < ?",
            Timestamp.from(Clock.systemUTC().instant().minus(retention)));
        if (deleted > 0) log.info("Deleted {} inbox entries older than {} days", deleted, retention.toDays());
    }


}
