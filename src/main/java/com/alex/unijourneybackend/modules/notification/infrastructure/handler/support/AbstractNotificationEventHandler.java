package com.alex.unijourneybackend.modules.notification.infrastructure.handler.support;

import java.util.Objects;

import org.springframework.lang.NonNull;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.events.application.dto.DomainEventEnvelope;
import com.alex.unijourneybackend.common.events.domain.model.DomainEvent;
import com.alex.unijourneybackend.modules.notification.infrastructure.delivery.NotificationDeliveryService;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.fasterxml.jackson.databind.ObjectMapper;

/** Sends a notification to a single recipient resolved from the event. */
public abstract class AbstractNotificationEventHandler<E extends DomainEvent>
    extends JsonDomainEventHandler<E> {

    protected final NotificationDeliveryService delivery;
    protected final UserRepositoryPort userPort;

    protected AbstractNotificationEventHandler(
        ObjectMapper objectMapper,
        NotificationDeliveryService delivery,
        UserRepositoryPort userPort
    ) {
        super(objectMapper);
        this.delivery = delivery;
        this.userPort = userPort;
    }

    protected abstract String resolveRecipientUsername(E event);

    protected String resolveMessage(E event) {
        return event.getPayload();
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

    @Override
    @Transactional
    public void handle(@NonNull DomainEventEnvelope envelope) {
        E event = deserialize(envelope);
        User recipient = findRecipient(event);

        delivery.deliver(
            recipient,
            eventType(),
            resolveMessage(event),
            envelope.key(),
            expiresInDays(),
            sendEmail(),
            sendWebSocket()
        );
    }

    private User findRecipient(E event) {
        String username = resolveRecipientUsername(event);
        return userPort
            .findByUsername(Objects.requireNonNull(username, "Username must not be null"))
            .orElseThrow(() -> new IllegalStateException("Notification recipient not found: " + username));
    }


}