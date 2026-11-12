package com.alex.unijourneybackend.modules.notification.infrastructure.handler;

import java.util.Objects;

import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.events.application.dto.DomainEventEnvelope;
import com.alex.unijourneybackend.modules.notification.application.port.in.SendAccountDeletionConfirmationUseCase;
import com.alex.unijourneybackend.modules.notification.infrastructure.handler.support.JsonDomainEventHandler;
import com.alex.unijourneybackend.modules.user.domain.event.UserDeletedEvent;
import com.fasterxml.jackson.databind.ObjectMapper;

@Component
public class UserDeletedEventHandler
    extends JsonDomainEventHandler<UserDeletedEvent> {

    private final SendAccountDeletionConfirmationUseCase confirmation;

    public UserDeletedEventHandler(
        ObjectMapper mapper,
        SendAccountDeletionConfirmationUseCase confirmation
    ) {
        super(mapper);
        this.confirmation = Objects.requireNonNull(confirmation);
    }

    @Override
    public String consumerName() {
        return "notification.user-deleted";
    }

    @Override
    public String eventType() {
        return UserDeletedEvent.EVENT_TYPE;
    }

    @Override
    protected Class<UserDeletedEvent> eventClass() {
        return UserDeletedEvent.class;
    }

    @Override
    public void handle(@NonNull DomainEventEnvelope envelope) {
        Objects.requireNonNull(envelope, "envelope cannot be null");
        UserDeletedEvent event = deserialize(envelope);

        confirmation.send(event.username(), event.eventId());
    }


}