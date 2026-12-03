
package com.alex.unijourneybackend.modules.notification.application.port.out;

import com.alex.unijourneybackend.modules.notification.application.dto.NotificationDeliveryMessage;

public interface WebSocketNotificationTransport {

    /**
     * Sends a notification to a specific authenticated user.
     *
     * @param username the recipient's authenticated username
     * @param eventType the notification event type
     * @param message the notification message
     */
    void send(String username, String eventType, NotificationDeliveryMessage message);

    /** Whether the user has at least one open WebSocket session on this instance. */
    boolean isConnected(String username);


}
