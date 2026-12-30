package com.alex.unijourneybackend.modules.degree_change.infrastructure.scheduling;

import java.time.Clock;
import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.modules.degree_change.application.port.out.DegreeChangeRepositoryPort;
import com.alex.unijourneybackend.modules.degree_change.domain.model.DegreeChangeRequest;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;

/** Closes the accepted requests nobody confirmed, so that the student can write another. The confirmation checks the time by itself. */
@Component
public class DegreeChangeExpiryScheduler {

    private static final Logger log = LoggerFactory.getLogger(DegreeChangeExpiryScheduler.class);

    private final DegreeChangeRepositoryPort requests;
    private final Clock clock;

    public DegreeChangeExpiryScheduler(DegreeChangeRepositoryPort requests, Clock clock) {
        this.requests = requests;
        this.clock = clock;
    }

    @Scheduled(cron = "${app.degree-change.expiry-cron:0 20 * * * ?}")
    @SchedulerLock(name = "degree-change-expiry", lockAtLeastFor = "PT1M")
    @Transactional
    public void expire() {
        Instant now = clock.instant();
        int expired = requests.expireAcceptedBefore(now.minus(DegreeChangeRequest.CONFIRMATION_TIME), now);
        if (expired > 0) log.info("Changes of degree course: {} accepted requests expired without a confirmation", expired);
    }
}
