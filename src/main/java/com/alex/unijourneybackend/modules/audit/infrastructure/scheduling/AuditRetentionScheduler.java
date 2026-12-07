package com.alex.unijourneybackend.modules.audit.infrastructure.scheduling;

import java.time.Clock;
import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.modules.audit.application.port.out.AuditEventRepositoryPort;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;

/** Deletes audit records past the retention period (5 years by default), nightly, on one instance. */
@Component
public class AuditRetentionScheduler {

    private static final Logger log = LoggerFactory.getLogger(AuditRetentionScheduler.class);
    private static final Duration MINIMUM = Duration.ofDays(366);

    private final AuditEventRepositoryPort repository;
    private final Duration retention;
    private final Clock clock;

    @Autowired
    public AuditRetentionScheduler(
        AuditEventRepositoryPort repository,
        @Value("${app.audit.retention:P1826D}") Duration retention
    ) {
        this(repository, retention, Clock.systemUTC());
    }

    AuditRetentionScheduler(AuditEventRepositoryPort repository, Duration retention, Clock clock) {
        // the table refuses to delete younger rows anyway: a shorter setting would only fail
        if (retention.compareTo(MINIMUM) < 0)
            throw new IllegalArgumentException("app.audit.retention must be at least " + MINIMUM.toDays() + " days");
        this.repository = repository;
        this.retention = retention;
        this.clock = clock;
    }

    @Scheduled(cron = "${app.audit.retention-cron:0 15 3 * * ?}")
    @SchedulerLock(name = "audit-retention", lockAtLeastFor = "PT1M")
    @Transactional
    public void purge() {
        int deleted = repository.deleteOlderThan(clock.instant().minus(retention));
        if (deleted > 0) log.info("Deleted {} audit records older than {} days", deleted, retention.toDays());
    }
}
