package com.alex.unijourneybackend.infrastructure.notification.websocket;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.infrastructure.config.mapping.WebSocketTopics;
import com.alex.unijourneybackend.infrastructure.websocket.WebSocketService;
import com.alex.unijourneybackend.modules.notification.application.port.out.NotificationSender;
import com.alex.unijourneybackend.modules.notification.domain.model.NotificationChannel;

@Component
public class WebSocketNotificationSender implements NotificationSender {

    private static final Logger log = LoggerFactory.getLogger(WebSocketNotificationSender.class);

    private final WebSocketService service;
    private final WebSocketTopics topics;

    public WebSocketNotificationSender(WebSocketService service, WebSocketTopics topics) {
        this.service = service;
        this.topics = topics;
    }

    @Override
    public void send(String username, String subject, String message) {
        String topic = topics.resolveTopic(subject);
        if (topic == null) {
            log.warn("No WebSocket topic mapped for notification type {}", subject);
            return;
        }
        service.sendWebSocketMessage(username, topic, message);
    }

    @Override
    public NotificationChannel channel() { return NotificationChannel.WEB_SOCKET; }


}
