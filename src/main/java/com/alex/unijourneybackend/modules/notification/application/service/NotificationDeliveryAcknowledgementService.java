package com.alex.unijourneybackend.modules.notification.application.service;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.modules.notification.application.port.out.NotificationDeliveryRepositoryPort;
import com.alex.unijourneybackend.modules.notification.domain.model.NotificationChannel;
import com.alex.unijourneybackend.modules.notification.domain.model.NotificationDelivery;
import com.alex.unijourneybackend.modules.notification.domain.valueobject.NotificationDeliveryStatus;

@Service
public class NotificationDeliveryAcknowledgementService {

    private final NotificationDeliveryRepositoryPort deliveryRepository;

    public NotificationDeliveryAcknowledgementService(NotificationDeliveryRepositoryPort deliveryRepository) {
        this.deliveryRepository = Objects.requireNonNull(deliveryRepository);
    }

    @Transactional
    public void acknowledge(UUID deliveryId, UUID authenticatedUserId, Instant now) {
        Objects.requireNonNull(deliveryId, "Delivery id is required");
        Objects.requireNonNull(authenticatedUserId, "Authenticated user id is required");
        Objects.requireNonNull(now, "Current time is required");

        NotificationDelivery delivery = deliveryRepository
            .findByIdForUpdate(deliveryId)
            .orElseThrow(() -> new IllegalStateException("Notification delivery not found: " + deliveryId));

        if (delivery.getChannel() != NotificationChannel.WEB_SOCKET) {
            throw new IllegalStateException("Acknowledgement is only supported for WebSocket deliveries");
        }

        if (!authenticatedUserId.equals(delivery.getRecipientUserId())) {
            throw new SecurityException("The authenticated user is not the delivery recipient");
        }

        if (delivery.getStatus() == NotificationDeliveryStatus.RECEIVED) return;

        delivery.markReceived(now);

        deliveryRepository.save(delivery);
    }


}