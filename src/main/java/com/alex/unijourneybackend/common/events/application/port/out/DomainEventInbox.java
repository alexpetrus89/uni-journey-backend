package com.alex.unijourneybackend.common.events.application.port.out;

import java.util.UUID;

/**
 * Executes a domain event handler once for a given event and consumer.
 */
public interface DomainEventInbox {

    /**
     * Executes the processing operation if the event has not already
     * been successfully consumed by the specified consumer.
     *
     * @return true if the operation was executed, false if already consumed
     */
    boolean executeOnce(UUID eventId, String consumerName, Runnable processing);


}