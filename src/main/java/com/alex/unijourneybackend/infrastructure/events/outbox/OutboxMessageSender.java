package com.alex.unijourneybackend.infrastructure.events.outbox;

import java.util.concurrent.CompletableFuture;

/** Outbound abstraction over the message broker used by the {@link OutboxRelay}. */
public interface OutboxMessageSender {

    CompletableFuture<Void> send(ClaimedMessage message);


}
