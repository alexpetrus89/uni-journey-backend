package com.alex.unijourneybackend.infrastructure.events.kafka;

/**
 * A Kafka record that cannot be a domain event (no event type header, no or invalid event id key).
 * Retrying cannot fix it, so the error handler sends it to the dead letter topic at once.
 */
public class MalformedDomainEventException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public MalformedDomainEventException(String message) {
        super(message);
    }

    public MalformedDomainEventException(String message, Throwable cause) {
        super(message, cause);
    }


}
