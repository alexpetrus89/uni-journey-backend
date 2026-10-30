package com.alex.unijourneybackend.infrastructure.events.outbox;


import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface OutboxMessageRepository extends JpaRepository<OutboxMessage, UUID> {

    @Query(value = """
        SELECT * FROM events.outbox_message
        WHERE (status = 'PENDING'    AND next_attempt_at <= now())
           OR (status = 'PROCESSING' AND last_attempt_at <= now() - (:staleAfterSeconds * interval '1 second'))
        ORDER BY created_at
        LIMIT :limit
        FOR UPDATE SKIP LOCKED
        """, nativeQuery = true)
    List<OutboxMessage> lockPendingBatch(@Param("limit") int limit, @Param("staleAfterSeconds") int staleAfterSeconds);

    @Modifying
    @Query("delete from OutboxMessage m where m.status = :status and m.createdAt < :before")
    int deleteByStatusOlderThan(@Param("status") OutboxMessageStatus status, @Param("before") Instant before);

    boolean existsByEventKey(String eventKey);


}
