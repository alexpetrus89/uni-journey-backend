
package com.alex.unijourneybackend.modules.notification.application.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.modules.notification.application.port.in.SendAccountDeletionConfirmationUseCase;
import com.alex.unijourneybackend.modules.notification.application.port.out.NotificationDeliveryRepositoryPort;
import com.alex.unijourneybackend.modules.notification.domain.model.NotificationDelivery;

@Service
public class SendAccountDeletionConfirmationService
    implements SendAccountDeletionConfirmationUseCase {

    private static final String SUBJECT = "Account deletion confirmation";

    private static final String MESSAGE = "Your account has been successfully deleted.";

    private final NotificationDeliveryRepositoryPort deliveryRepository;
    private final Clock clock;

    public SendAccountDeletionConfirmationService(
        NotificationDeliveryRepositoryPort deliveryRepository,
        Clock clock
    ) {
        this.deliveryRepository = Objects.requireNonNull(deliveryRepository);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    @Transactional
    public void send(String emailAddress, UUID eventId) {

        Objects.requireNonNull(eventId, "Event id is required");

        if (emailAddress == null || emailAddress.isBlank())
            throw new IllegalArgumentException("Email address is required");

        Instant now = Instant.now(clock);

        NotificationDelivery delivery = NotificationDelivery.createEmail(
            UUID.randomUUID(),
            null, // No Notification: the user was deleted
            eventId,
            null, // No recipient user ID
            emailAddress.trim(),
            SUBJECT,
            MESSAGE,
            now,
            now
        );

        deliveryRepository.saveIfNew(Objects.requireNonNull(delivery, "Notification delivery is required"));
    }


}
