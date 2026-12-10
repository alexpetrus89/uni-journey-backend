package com.alex.unijourneybackend.modules.notification.infrastructure.handler.support;

import com.alex.unijourneybackend.modules.notification.application.dto.NotificationContent;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.events.application.dto.DomainEventEnvelope;
import com.alex.unijourneybackend.common.events.domain.model.DomainEvent;
import com.alex.unijourneybackend.modules.notification.application.command.CreateNotificationCommand;
import com.alex.unijourneybackend.modules.notification.application.command.NotificationRecipient;
import com.alex.unijourneybackend.modules.notification.application.port.in.CreateNotificationUseCase;
import com.alex.unijourneybackend.modules.notification.domain.model.NotificationChannel;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import tools.jackson.databind.ObjectMapper;

public abstract class AbstractMultiRecipientNotificationEventHandler<E extends DomainEvent>
        extends JsonDomainEventHandler<E> {

    protected final CreateNotificationUseCase createNotification;

    protected AbstractMultiRecipientNotificationEventHandler(
        ObjectMapper objectMapper,
        CreateNotificationUseCase createNotification
    ) {
        super(objectMapper);
        this.createNotification = Objects.requireNonNull(createNotification);
    }

    protected abstract List<Recipient> resolveRecipients(E event);

    protected int expiresInDays() {
        return NotificationDefaults.EXPIRES_IN_DAYS;
    }

    protected static NotificationRecipient resolveRecipient(User user) {
        return NotificationRecipient.from(user);
    }

    @Override
    @Transactional
    public void handle(DomainEventEnvelope envelope) {
        E event = deserialize(envelope);

        List<Recipient> recipients = Objects.requireNonNull(
            resolveRecipients(event),
            "Resolved recipients must not be null"
        );

        for (Recipient recipient : recipients) {
            Objects.requireNonNull(recipient, "Recipient entry must not be null");

            createNotification.create(
                new CreateNotificationCommand(
                    recipient.recipient(),
                    event.eventType(),
                    recipient.content(),
                    event.eventId(),
                    expiresInDays(),
                    recipient.channels()
                )
            );
        }
    }

    public record Recipient(
        NotificationRecipient recipient,
        NotificationContent content,
        Set<NotificationChannel> channels
    ) {
        public Recipient {
            Objects.requireNonNull(recipient, "recipient must not be null");

            Objects.requireNonNull(content, "content must not be null");

            Objects.requireNonNull(channels, "channels must not be null");
            channels = Set.copyOf(channels);
        }

        public static Recipient of(User user, NotificationContent content) {
            return new Recipient(
                NotificationRecipient.from(user),
                content,
                Set.of(NotificationChannel.EMAIL, NotificationChannel.WEB_SOCKET)
            );
        }

        public static Recipient emailOnly(User user, NotificationContent content) {
            return new Recipient(
                NotificationRecipient.from(user),
                content,
                Set.of(NotificationChannel.EMAIL)
            );
        }

        public static Recipient webSocketOnly(User user, NotificationContent content) {
            return new Recipient(
                NotificationRecipient.from(user),
                content,
                Set.of(NotificationChannel.WEB_SOCKET)
            );
        }
    }


}