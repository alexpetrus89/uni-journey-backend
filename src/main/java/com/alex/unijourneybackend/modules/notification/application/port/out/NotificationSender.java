package com.alex.unijourneybackend.modules.notification.application.port.out;

import com.alex.unijourneybackend.modules.notification.domain.model.NotificationChannel;

public interface NotificationSender {

    /** The delivery channel served by this sender. */
    NotificationChannel channel();

    /**
     * Sends a notification to the specified user.
     * @param username the username of the user to notify
     * @param subject the subject of the notification
     * @param message the message of the notification
     */
    void send(String username, String subject, String message);


}
