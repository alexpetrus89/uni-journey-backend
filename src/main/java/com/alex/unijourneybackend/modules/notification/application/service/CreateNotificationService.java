
package com.alex.unijourneybackend.modules.notification.application.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.modules.notification.application.command.CreateNotificationCommand;
import com.alex.unijourneybackend.modules.notification.application.port.in.CreateNotificationUseCase;
import com.alex.unijourneybackend.modules.notification.application.port.out.NotificationDeliveryRepositoryPort;
import com.alex.unijourneybackend.modules.notification.application.port.out.NotificationRepositoryPort;
import com.alex.unijourneybackend.modules.notification.domain.model.Notification;
import com.alex.unijourneybackend.modules.notification.domain.model.NotificationChannel;
import com.alex.unijourneybackend.modules.notification.domain.model.NotificationDelivery;

@Service
public class CreateNotificationService implements CreateNotificationUseCase {

    private final NotificationRepositoryPort notificationRepository;
    private final NotificationDeliveryRepositoryPort deliveryRepository;
    private final Clock clock;

    public CreateNotificationService(
        NotificationRepositoryPort notificationRepository,
        NotificationDeliveryRepositoryPort deliveryRepository,
        Clock clock
    ) {
        this.notificationRepository = Objects.requireNonNull(notificationRepository);
        this.deliveryRepository = Objects.requireNonNull(deliveryRepository);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    @Transactional
    public boolean create(CreateNotificationCommand command) {

        Objects.requireNonNull(command, "Notification command is required");

        if (command.channels() == null || command.channels().isEmpty())
            throw new IllegalArgumentException("At least one notification channel must be selected");

        var recipient = command.recipient();

        UUID eventId = Objects.requireNonNull(command.eventId(), "Event id is required");

        LocalDateTime notificationTime = LocalDateTime.now(clock);
        Instant deliveryTime = Instant.now(clock);

        Notification notification = Notification.create(
            recipient.userId(),
            command.type(),
            command.message(),
            eventId.toString(),
            command.expiresInDays(),
            notificationTime
        );

        var savedNotification = notificationRepository.saveIfNew(Objects.requireNonNull(notification, "Notification is required"));

        if (savedNotification.isEmpty()) return false;

        Notification persistedNotification = savedNotification.get();

        Long notificationId = Objects.requireNonNull(persistedNotification.getId(),  "Persisted notification must have an id");
        UUID recipientUserId = recipient.userId().id();

        for (NotificationChannel channel : command.channels()) {

            NotificationDelivery delivery = createDelivery(
                channel,
                notificationId,
                eventId,
                recipientUserId,
                recipient.emailAddress(),
                NotificationSubjects.of(command.type()),   // e-mail subject; the type stays the notification key
                command.message(),
                deliveryTime
            );

            var savedDelivery = deliveryRepository.saveIfNew(Objects.requireNonNull(delivery, "Notification delivery is required"));

            if (savedDelivery.isEmpty()) {
                throw new IllegalStateException(
                    "Notification delivery already exists for event "
                        + eventId
                        + ", recipient "
                        + delivery.getRecipientKey()
                        + ", channel "
                        + channel
                );
            }
        }

        return true;
    }

    private NotificationDelivery createDelivery(
        NotificationChannel channel,
        Long notificationId,
        UUID eventId,
        UUID recipientUserId,
        String recipientEmail,
        String subject,
        String message,
        Instant now
    ) {

        return switch (channel) {

            case EMAIL -> NotificationDelivery.createEmail(
                UUID.randomUUID(),
                notificationId,
                eventId,
                recipientUserId,
                recipientEmail,
                subject,
                message,
                now,
                now
            );

            case WEB_SOCKET -> NotificationDelivery.createWebSocket(
                UUID.randomUUID(),
                notificationId,
                eventId,
                recipientUserId,
                subject,
                message,
                now,
                now
            );
        };
    }


}
