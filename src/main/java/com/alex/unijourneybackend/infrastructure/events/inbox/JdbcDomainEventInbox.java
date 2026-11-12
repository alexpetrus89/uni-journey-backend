package com.alex.unijourneybackend.infrastructure.events.inbox;

import java.util.Objects;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.events.application.port.out.DomainEventInbox;

@Component
public class JdbcDomainEventInbox implements DomainEventInbox {

    private static final String INSERT_CONSUMED_EVENT = """
            INSERT INTO events.consumed_event (
                event_id,
                consumer_name,
                consumed_at
            )
            VALUES (?, ?, CURRENT_TIMESTAMP)
            ON CONFLICT (event_id, consumer_name) DO NOTHING
            """;

    private final JdbcTemplate jdbcTemplate;

    public JdbcDomainEventInbox(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    @Transactional
    public boolean executeOnce(UUID eventId, String consumerName, Runnable processing) {
        Objects.requireNonNull(eventId, "Event ID cannot be null");
        Objects.requireNonNull(consumerName, "Consumer name cannot be null");
        Objects.requireNonNull(processing, "Processing operation cannot be null");

        if (consumerName.isBlank())
            throw new IllegalArgumentException("Consumer name cannot be blank");

        int inserted = jdbcTemplate.update(INSERT_CONSUMED_EVENT, eventId, consumerName);

        if (inserted == 0) return false;

        processing.run();

        return true;
    }


}