package com.alex.unijourneybackend.infrastructure.events.outbox;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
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
    private static final int STALE_PROCESSING_SECONDS = 240;   // oltre questa soglia, un messaggio "in corso" è considerato perso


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

    @SuppressWarnings("null")
    @Transactional
    public void markSent(UUID id, UUID claimToken) {
        findCurrentClaim(id, claimToken)
            .ifPresentOrElse(claimed -> Objects.requireNonNull(claimed).markSent(), () -> logStaleCallback(id, claimToken, "markSent"));
    }

    @Transactional
    public void recordFailure(UUID id, UUID claimToken, String error) {
        Objects.requireNonNull(error, "error cannot be null");
        Objects.requireNonNull(claimToken, "claimToken cannot be null");

        findCurrentClaim(id, claimToken).ifPresentOrElse(message -> {

            if (message.hasExceededRetryLimit(MAX_RETRIES)) {

                message.markFailed(error);

                log.error(
                    "Outbox message permanently failed: id={} type={} error={}",
                    message.getId(),
                    message.getEventType(),
                    error
                );

            } else {
                message.scheduleRetry(error);
            }

        }, () -> logStaleCallback(id, claimToken, "recordFailure"));
    }

    /**
     * Purge sent messages older than the retention period.
     * @return the number of deleted messages
     */
    @Transactional
    public int purgeSent(Duration retention) {

        Objects.requireNonNull(retention, "retention cannot be null");

        if (retention.isNegative())
            throw new IllegalArgumentException("retention cannot be negative");

        return repository.deleteByStatusOlderThan(OutboxMessageStatus.SENT, Instant.now().minus(retention));
    }


    private Optional<OutboxMessage> findCurrentClaim(UUID id, UUID claimToken) {

        Objects.requireNonNull(id, "id cannot be null");
        Objects.requireNonNull(claimToken, "claimToken cannot be null");

        return repository.findClaimedMessage(id, claimToken, OutboxMessageStatus.PROCESSING);
    }

    private void logStaleCallback(UUID id, UUID claimToken, String operation) {
        log.debug("Ignoring stale outbox callback: operation={} id={} claimToken={}", operation, id, claimToken);
    }


}



