package com.alex.unijourneybackend.modules.notification.infrastructure.handler.support;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

import org.springframework.lang.NonNull;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.events.application.dto.DomainEventEnvelope;
import com.alex.unijourneybackend.common.events.domain.model.DomainEvent;
import com.alex.unijourneybackend.modules.notification.application.command.CreateNotificationCommand;
import com.alex.unijourneybackend.modules.notification.application.command.NotificationRecipient;
import com.alex.unijourneybackend.modules.notification.application.port.in.CreateNotificationUseCase;
import com.alex.unijourneybackend.modules.notification.domain.event.NotificationMessageEvent;
import com.alex.unijourneybackend.modules.notification.domain.model.NotificationChannel;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.fasterxml.jackson.databind.ObjectMapper;

public abstract class AbstractNotificationEventHandler<E extends DomainEvent>
        extends JsonDomainEventHandler<E> {

    protected final CreateNotificationUseCase createNotification;
    protected final UserRepositoryPort userPort;

    protected AbstractNotificationEventHandler(
        ObjectMapper objectMapper,
        CreateNotificationUseCase createNotification,
        UserRepositoryPort userPort
    ) {
        super(objectMapper);

        this.createNotification = Objects.requireNonNull(createNotification);
        this.userPort = Objects.requireNonNull(userPort);
    }

    protected abstract String resolveRecipientUsername(E event);

    protected String resolveMessage(E event) {
        Objects.requireNonNull(event, "event must not be null");

        if (event instanceof NotificationMessageEvent notificationEvent)
            return notificationEvent.message();

        throw new IllegalStateException("No notification message resolver configured for event type: "  + event.eventType());
    }

    protected int expiresInDays() {
        return NotificationDefaults.EXPIRES_IN_DAYS;
    }

    protected boolean sendEmail() {
        return true;
    }

    protected boolean sendWebSocket() {
        return true;
    }

    protected Set<NotificationChannel> channels() {
        EnumSet<NotificationChannel> selected =
            EnumSet.noneOf(NotificationChannel.class);

        if (sendEmail())
            selected.add(NotificationChannel.EMAIL);

        if (sendWebSocket())
            selected.add(NotificationChannel.WEB_SOCKET);

        return Set.copyOf(selected);
    }

    @Override
    @Transactional
    public void handle(@NonNull DomainEventEnvelope envelope) {
        E event = deserialize(envelope);

        String username = Objects.requireNonNull(
            resolveRecipientUsername(event),
            "Resolved recipient username must not be null"
        );

        User user = userPort
            .findByUsername(username)
            .orElseThrow(() -> new IllegalStateException("Notification recipient not found: " + username));

        NotificationRecipient recipient = NotificationRecipient.from(user);

        createNotification.create(
            new CreateNotificationCommand(
                recipient,
                event.eventType(),
                resolveMessage(event),
                event.eventId(),
                expiresInDays(),
                channels()
            )
        );
    }


}