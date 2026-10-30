package com.alex.unijourneybackend.modules.notification.infrastructure.handler.support;

import java.util.List;

import org.springframework.lang.NonNull;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.events.application.dto.DomainEventEnvelope;
import com.alex.unijourneybackend.common.events.domain.model.DomainEvent;
import com.alex.unijourneybackend.modules.notification.infrastructure.delivery.NotificationDeliveryService;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.fasterxml.jackson.databind.ObjectMapper;

/** Sends a notification to each recipient resolved from the event. */
public abstract class AbstractMultiRecipientNotificationEventHandler<E extends DomainEvent>
    extends JsonDomainEventHandler<E> {

    protected final NotificationDeliveryService delivery;

    protected AbstractMultiRecipientNotificationEventHandler(
        ObjectMapper objectMapper,
        NotificationDeliveryService delivery
    ) {
        super(objectMapper);
        this.delivery = delivery;
    }

    protected abstract List<Recipient> resolveRecipients(E event);

    protected int expiresInDays() {
        return NotificationDefaults.EXPIRES_IN_DAYS;
    }

    @Override
    @Transactional
    public void handle(@NonNull DomainEventEnvelope envelope) {
        E event = deserialize(envelope);

        resolveRecipients(event).forEach(recipient -> delivery.deliver(
            recipient.user(),
            eventType(),
            recipient.message(),
            envelope.key(),
            expiresInDays(),
            recipient.sendEmail(),
            recipient.sendWebSocket()));
    }

    public record Recipient(User user, String message, boolean sendEmail, boolean sendWebSocket) {

        public static Recipient of(User user, String message) {
            return new Recipient(user, message, true, true);
        }

        public static Recipient emailOnly(User user, String message) {
            return new Recipient(user, message, true, false);
        }

        public static Recipient webSocketOnly(User user, String message) {
            return new Recipient(user, message, false, true);
        }
    }


}