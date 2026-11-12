
package com.alex.unijourneybackend.infrastructure.notification.websocket;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.infrastructure.web.registry.UniJourneyPathsRegistry;
import com.alex.unijourneybackend.infrastructure.websocket.WebSocketService;
import com.alex.unijourneybackend.modules.notification.application.dto.NotificationDeliveryMessage;
import com.alex.unijourneybackend.modules.notification.application.port.out.WebSocketNotificationTransport;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

@Component
public class WebSocketNotificationTransportAdapter
    implements WebSocketNotificationTransport {

    private final WebSocketService webSocketService;
    private final UniJourneyPathsRegistry pathsRegistry;
    private final ObjectMapper objectMapper;

    public WebSocketNotificationTransportAdapter(
        WebSocketService webSocketService,
        UniJourneyPathsRegistry pathsRegistry,
        ObjectMapper objectMapper
    ) {
        this.webSocketService = webSocketService;
        this.pathsRegistry = pathsRegistry;
        this.objectMapper = objectMapper;
    }

    @Override
    public void send(String username, String eventType, NotificationDeliveryMessage message) {
        try {
            String destination = pathsRegistry
                .getWebSocketTopics()
                .resolveTopic(eventType);

            String payload = objectMapper.writeValueAsString(message);

            webSocketService.sendWebSocketMessage(username, destination, payload);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Unable to serialize notification delivery message", ex);
        }
    }


}
