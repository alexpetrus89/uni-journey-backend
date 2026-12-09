package com.alex.unijourneybackend.modules.registration.infrastructure.scheduling;

import java.time.Clock;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.modules.registration.application.port.out.PendingRegistrationRepositoryPort;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;

/** Registrations never confirmed carry personal data: they are deleted once their link expired. */
@Component
public class PendingRegistrationPurgeScheduler {

    private static final Logger log = LoggerFactory.getLogger(PendingRegistrationPurgeScheduler.class);

    private final PendingRegistrationRepositoryPort port;
    private final Clock clock;

    public PendingRegistrationPurgeScheduler(PendingRegistrationRepositoryPort port, Clock clock) {
        this.port = port;
        this.clock = clock;
    }

    @Scheduled(cron = "${app.registration.purge-cron:0 15 * * * ?}")
    @SchedulerLock(name = "pending-registration-purge", lockAtLeastFor = "PT1M")
    @Transactional
    public void purge() {
        int deleted = port.deleteExpired(clock.instant());
        if (deleted > 0) log.info("Deleted {} expired pending registrations", deleted);
    }
}
