package com.alex.unijourneybackend.infrastructure.websocket;

/**
 * What the admin "Message broker" page shows ({@code GET /api/v1/system/websocket}).
 *
 * @param broker           {@code relay} (RabbitMQ) or {@code simple} (in-memory, one instance)
 * @param brokerAvailable  relay: the system connection to RabbitMQ is up; simple: always true
 * @param relayAddress     host:port/vhost of RabbitMQ, null with the simple broker
 * @param stompConnections TCP connections this instance keeps open to RabbitMQ: one per browser
 *                         session plus the system one; 0 with the simple broker
 * @param connectedUsers   users with an open WebSocket, on every instance (relay) or on this one
 */
public record WebSocketBrokerStatus(
    String broker,
    boolean brokerAvailable,
    String relayAddress,
    int stompConnections,
    int connectedUsers
) {}
