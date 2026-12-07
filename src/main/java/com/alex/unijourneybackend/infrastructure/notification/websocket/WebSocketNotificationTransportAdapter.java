
package com.alex.unijourneybackend.infrastructure.notification.websocket;

import org.springframework.messaging.simp.user.SimpUser;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.infrastructure.web.registry.UniJourneyPathsRegistry;
import com.alex.unijourneybackend.infrastructure.websocket.WebSocketService;
import com.alex.unijourneybackend.modules.notification.application.dto.NotificationDeliveryMessage;
import com.alex.unijourneybackend.modules.notification.application.port.out.WebSocketNotificationTransport;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * Pushes a notification over STOMP to the user's {@code /user/topic/...} destination.
 *
 * <p>With the RabbitMQ relay ({@code app.websocket.broker=relay}) the injected
 * {@link SimpUserRegistry} is Spring's {@code MultiServerUserRegistry}: it merges the users
 * connected to this instance with those the other instances broadcast every few seconds, so
 * {@link #isConnected} is true wherever the browser is connected, and the message reaches it
 * through the broker. A browser that connected in the last ~10 s may not be visible yet on the
 * other instances: the delivery is then SKIPPED and the notification shows up on the next load.
 */
@Component
public class WebSocketNotificationTransportAdapter
    implements WebSocketNotificationTransport {

    private final WebSocketService webSocketService;
    private final UniJourneyPathsRegistry pathsRegistry;
    private final ObjectMapper objectMapper;
    private final SimpUserRegistry users;

    public WebSocketNotificationTransportAdapter(
        WebSocketService webSocketService,
        UniJourneyPathsRegistry pathsRegistry,
        ObjectMapper objectMapper,
        SimpUserRegistry users
    ) {
        this.webSocketService = webSocketService;
        this.pathsRegistry = pathsRegistry;
        this.objectMapper = objectMapper;
        this.users = users;
    }

    @Override
    public boolean isConnected(String username) {
        SimpUser user = users.getUser(username);
        return user != null && user.hasSessions();
    }

    @Override
    public void send(String username, String eventType, NotificationDeliveryMessage message) {
        try {
            String destination = pathsRegistry
                .getWebSocketTopics()
                .resolveTopic(eventType);

            String payload = objectMapper.writeValueAsString(message);

            webSocketService.sendWebSocketMessage(username, destination, payload);
        } catch (JacksonException ex) {
            throw new IllegalStateException("Unable to serialize notification delivery message", ex);
        }
    }


}
