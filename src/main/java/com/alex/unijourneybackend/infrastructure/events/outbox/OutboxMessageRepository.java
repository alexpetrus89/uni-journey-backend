package com.alex.unijourneybackend.infrastructure.events.outbox;


import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

interface OutboxMessageRepository extends JpaRepository<OutboxMessage, UUID> {

    @Query(value = """
        SELECT * FROM events.outbox_message
        WHERE (status = 'PENDING'    AND next_attempt_at <= now())
           OR (status = 'PROCESSING' AND last_attempt_at <= now() - (:staleAfterSeconds * interval '1 second'))
        ORDER BY created_at, id
        LIMIT :limit
        FOR UPDATE SKIP LOCKED
        """, nativeQuery = true)
    List<OutboxMessage> lockPendingBatch(@Param("limit") int limit, @Param("staleAfterSeconds") int staleAfterSeconds);


    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        select m from OutboxMessage m
        where m.id = :id
            and m.claimToken = :claimToken
            and m.status = :status
    """)
    Optional<OutboxMessage> findClaimedMessage(
        @Param("id") UUID id,
        @Param("claimToken") UUID claimToken,
        @Param("status") OutboxMessageStatus status
    );

    @Modifying
    @Query("delete from OutboxMessage m where m.status = :status and m.createdAt < :before")
    int deleteByStatusOlderThan(@Param("status") OutboxMessageStatus status, @Param("before") Instant before);

    boolean existsByEventId(UUID eventId);


}
