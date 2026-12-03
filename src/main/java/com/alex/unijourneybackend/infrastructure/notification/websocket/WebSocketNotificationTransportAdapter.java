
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
