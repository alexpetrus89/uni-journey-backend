package com.alex.unijourneybackend.infrastructure.events.outbox;

import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;

/** Periodically forwards pending outbox messages to the message broker. */
@Component
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final OutboxStateService stateService;
    private final OutboxMessageSender sender;

    public OutboxRelay(OutboxStateService stateService, OutboxMessageSender sender) {
        this.stateService = stateService;
        this.sender = sender;
    }

    /** Runs on every instance: claimPendingBatch splits the rows with FOR UPDATE SKIP LOCKED. */
    @Scheduled(fixedDelay = 5000)
    public void relayPendingMessages() {
        stateService.claimPendingBatch().forEach(this::relay);
    }

    /** Every night at 02:30, on one instance only. */
    @Scheduled(cron = "0 30 2 * * ?")
    @SchedulerLock(name = "outbox-purge", lockAtLeastFor = "PT1M")
    public void purgeSentMessages() {
        int deleted = stateService.purgeSent(Duration.ofDays(7));
        log.info("Purged {} sent outbox messages", deleted);
    }

    private void relay(ClaimedMessage message) {
        try {
            sender.send(message).whenComplete((result, error) -> onSendCompleted(message, error));
        } catch (RuntimeException e) {
            stateService.recordFailure(message.id(), message.claimToken(), e.toString());
        }
    }

    private void onSendCompleted(ClaimedMessage message, Throwable error) {
        try {
            if (error == null) {
                stateService.markSent(message.id(), message.claimToken());
                log.info("Outbox message relayed: type={} key={}", message.eventType(), message.eventId());
            } else {
                log.warn("Outbox relay failed: type={} key={}", message.eventType(), message.eventId(), error);
                stateService.recordFailure(message.id(), message.claimToken(), error.toString());
            }
        } catch (RuntimeException e) {
            // il messaggio resta PROCESSING: verrà ripreso dopo STALE_PROCESSING_SECONDS
            log.error("Could not update outbox state for message {}", message.id(), e);
        }
    }


}

