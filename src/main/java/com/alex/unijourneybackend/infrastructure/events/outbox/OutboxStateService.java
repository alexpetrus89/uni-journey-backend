package com.alex.unijourneybackend.infrastructure.events.outbox;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Transactional state transitions of outbox messages.
 * Kept in a separate bean so that each call goes through the Spring proxy
 * (no self-invocation issues, also when invoked from broker callbacks).
 */
@Service
public class OutboxStateService {

    private static final Logger log = LoggerFactory.getLogger(OutboxStateService.class);
    private static final int BATCH_SIZE = 50;
    private static final int MAX_RETRIES = 5;
    private static final int STALE_PROCESSING_SECONDS = 120;   // oltre questa soglia, un messaggio "in corso" è considerato perso


    private final OutboxMessageRepository repository;

    @SuppressWarnings("unused")
    OutboxStateService(OutboxMessageRepository repository) {
        this.repository = repository;
    }

    /** Locks a batch of due messages and marks them PROCESSING; the commit releases the row locks. */
    @Transactional
    public List<ClaimedMessage> claimPendingBatch() {
        List<OutboxMessage> batch = repository.lockPendingBatch(BATCH_SIZE, STALE_PROCESSING_SECONDS);
        for (OutboxMessage message : batch)
            message.markProcessing();
        return batch.stream().map(ClaimedMessage::from).toList();
    }

    @Transactional
    public void markSent(UUID id) {
        repository
            // null-safety garantita dal contratto dichiarato nel port (id)
            .findById(Objects.requireNonNull(id, "id must not be null"))
            .ifPresent(message -> Objects.requireNonNull(message, "message must not be null")
            .markSent());
    }

    @Transactional
    public void recordFailure(UUID id, String error) {
        repository.findById(Objects.requireNonNull(id, "id must not be null"))
            .ifPresent(message -> {
                if (message.hasExceededRetryLimit(MAX_RETRIES)) {
                    message.markFailed(error);
                    // aggancia qui un alert in Grafana
                    log.error("Outbox message permanently failed: id={} type={} error={}", message.getId(), message.getEventType(), error);
                } else {
                    message.scheduleRetry(error);
                }
            });
    }

    /**
     * Purge sent messages older than the retention period.
     * @return the number of deleted messages
     */
    @Transactional
    public int purgeSent(Duration retention) {
        return repository.deleteByStatusOlderThan(OutboxMessageStatus.SENT, Instant.now().minus(retention));
    }


}
