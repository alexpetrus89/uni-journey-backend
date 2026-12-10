
package com.alex.unijourneybackend.modules.notification.application.service;

import com.alex.unijourneybackend.modules.notification.application.dto.RenderedNotification;
import com.alex.unijourneybackend.modules.notification.application.port.out.NotificationContentRenderer;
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
    private final NotificationContentRenderer renderer;
    private final Clock clock;

    public CreateNotificationService(
        NotificationRepositoryPort notificationRepository,
        NotificationDeliveryRepositoryPort deliveryRepository,
        NotificationContentRenderer renderer,
        Clock clock
    ) {
        this.notificationRepository = Objects.requireNonNull(notificationRepository);
        this.deliveryRepository = Objects.requireNonNull(deliveryRepository);
        this.renderer = Objects.requireNonNull(renderer);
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
        RenderedNotification rendered = renderer.render(command.content());

        Notification notification = Notification.create(
            recipient.userId(),
            command.type(),
            rendered.text(),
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
                rendered,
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
        RenderedNotification rendered,
        Instant now
    ) {

        return switch (channel) {

            case EMAIL -> NotificationDelivery.createEmail(
                UUID.randomUUID(),
                notificationId,
                eventId,
                recipientUserId,
                recipientEmail,
                rendered.subject(),
                rendered.emailText(),
                rendered.emailHtml(),
                now,
                now
            );

            case WEB_SOCKET -> NotificationDelivery.createWebSocket(
                UUID.randomUUID(),
                notificationId,
                eventId,
                recipientUserId,
                rendered.subject(),
                rendered.text(),
                now,
                now
            );
        };
    }


}
