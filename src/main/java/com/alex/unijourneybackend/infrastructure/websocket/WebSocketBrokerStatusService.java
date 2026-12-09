package com.alex.unijourneybackend.infrastructure.websocket;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.messaging.simp.stomp.StompBrokerRelayMessageHandler;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.stereotype.Service;

/** Reads the live state of the STOMP broker (relay to RabbitMQ, or the in-memory one). */
@Service
public class WebSocketBrokerStatusService {

    private final ObjectProvider<StompBrokerRelayMessageHandler> relay;
    private final SimpUserRegistry users;

    public WebSocketBrokerStatusService(ObjectProvider<StompBrokerRelayMessageHandler> relay, SimpUserRegistry users) {
        this.relay = relay;
        this.users = users;
    }

    public WebSocketBrokerStatus status() {
        StompBrokerRelayMessageHandler handler = relay.getIfAvailable();
        if (handler == null)
            return new WebSocketBrokerStatus("simple", true, null, 0, users.getUserCount());
        return new WebSocketBrokerStatus(
            "relay",
            handler.isBrokerAvailable(),
            handler.getRelayHost() + ":" + handler.getRelayPort() + "/" + handler.getVirtualHost(),
            handler.getConnectionCount(),
            users.getUserCount());
    }


}
