package com.alex.unijourneybackend.modules.notification.application.command;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import com.alex.unijourneybackend.modules.notification.domain.model.NotificationChannel;

public record CreateNotificationCommand(
    NotificationRecipient recipient,
    String type,
    String message,
    UUID eventId,
    int expiresInDays,
    Set<NotificationChannel> channels
) {

    public CreateNotificationCommand {
        Objects.requireNonNull(recipient, "Recipient must not be null");
        Objects.requireNonNull(eventId, "Event ID must not be null");

        if (type == null || type.isBlank())
            throw new IllegalArgumentException("Notification type must not be blank");

        if (message == null || message.isBlank())
            throw new IllegalArgumentException("Notification message must not be blank");

        if (expiresInDays <= 0)
            throw new IllegalArgumentException("Expiration days must be greater than zero");

        Objects.requireNonNull(channels, "Channels must not be null");

        if (channels.isEmpty())
            throw new IllegalArgumentException("At least one delivery channel must be selected");

        channels = Set.copyOf(channels);
    }


}