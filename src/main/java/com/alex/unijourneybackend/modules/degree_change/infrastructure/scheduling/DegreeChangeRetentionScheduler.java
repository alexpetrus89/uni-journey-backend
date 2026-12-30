package com.alex.unijourneybackend.modules.degree_change.infrastructure.scheduling;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.modules.degree_change.application.port.out.DegreeChangeRepositoryPort;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;

/**
 * GDPR storage limitation: the files of a request go some time after it is closed (the request stays, it is part of the
 * career), and so do the drafts nobody has touched for as long.
 */
@Component
public class DegreeChangeRetentionScheduler {

    private static final Logger log = LoggerFactory.getLogger(DegreeChangeRetentionScheduler.class);

    private final DegreeChangeRepositoryPort requests;
    private final Duration retention;
    private final Clock clock;

    public DegreeChangeRetentionScheduler(
        DegreeChangeRepositoryPort requests,
        @Value("${app.privacy.degree-change-retention:P365D}") Duration retention,
        Clock clock
    ) {
        this.requests = requests;
        this.retention = retention;
        this.clock = clock;
    }

    @Scheduled(cron = "${app.privacy.cron:0 45 3 * * ?}")
    @SchedulerLock(name = "degree-change-retention", lockAtLeastFor = "PT1M")
    @Transactional
    public void purge() {
        Instant cutoff = clock.instant().minus(retention);
        int files = requests.deleteAttachmentsClosedBefore(cutoff);
        int drafts = requests.deleteDraftsUntouchedSince(cutoff);
        if (files + drafts > 0) log.info("Changes of degree course: deleted {} old attachments and {} forgotten drafts", files, drafts);
    }
}
