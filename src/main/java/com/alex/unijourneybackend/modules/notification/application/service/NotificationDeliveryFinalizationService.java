
package com.alex.unijourneybackend.modules.notification.application.service;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.modules.notification.application.dto.NotificationDeliveryResult;
import com.alex.unijourneybackend.modules.notification.application.port.out.NotificationDeliveryAttemptRepositoryPort;
import com.alex.unijourneybackend.modules.notification.application.port.out.NotificationDeliveryRepositoryPort;
import com.alex.unijourneybackend.modules.notification.domain.model.NotificationChannel;
import com.alex.unijourneybackend.modules.notification.domain.model.NotificationDelivery;
import com.alex.unijourneybackend.modules.notification.domain.model.NotificationDeliveryAttempt;
import com.alex.unijourneybackend.modules.notification.domain.valueobject.NotificationDeliveryAttemptStatus;
import com.alex.unijourneybackend.modules.notification.domain.valueobject.NotificationDeliveryStatus;

@Service
public class NotificationDeliveryFinalizationService {

    private final NotificationDeliveryRepositoryPort deliveryRepository;
    private final NotificationDeliveryAttemptRepositoryPort attemptRepository;

    private final int maxAttempts;
    private final Duration retryDelay;
    private final Duration acknowledgementTimeout;

    public NotificationDeliveryFinalizationService(
        NotificationDeliveryRepositoryPort deliveryRepository,
        NotificationDeliveryAttemptRepositoryPort attemptRepository,
        @Value("${app.notification.delivery.max-attempts:5}") int maxAttempts,
        @Value("${app.notification.delivery.retry-delay:PT1M}") Duration retryDelay,
        @Value("${app.notification.delivery.acknowledgement-timeout:PT30S}") Duration acknowledgementTimeout
    ) {
        this.deliveryRepository = Objects.requireNonNull(deliveryRepository);
        this.attemptRepository = Objects.requireNonNull(attemptRepository);

        if (maxAttempts <= 0)
            throw new IllegalArgumentException("Max attempts must be greater than zero");

        if (retryDelay.isNegative() || retryDelay.isZero())
            throw new IllegalArgumentException("Retry delay must be positive");

        if (acknowledgementTimeout.isNegative() || acknowledgementTimeout.isZero())
            throw new IllegalArgumentException("Acknowledgement timeout must be positive");

        this.maxAttempts = maxAttempts;
        this.retryDelay = retryDelay;
        this.acknowledgementTimeout = acknowledgementTimeout;
    }

    @Transactional
    public void finalizeAttempt(UUID deliveryId, UUID attemptId, NotificationDeliveryResult result, Instant now) {
        Objects.requireNonNull(deliveryId, "Delivery id is required");
        Objects.requireNonNull(attemptId, "Attempt id is required");
        Objects.requireNonNull(result, "Delivery result is required");
        Objects.requireNonNull(now, "Current time is required");

        NotificationDelivery delivery = deliveryRepository
            .findByIdForUpdate(deliveryId)
            .orElseThrow(() -> new IllegalStateException("Notification delivery not found: " + deliveryId));

        NotificationDeliveryAttempt attempt = attemptRepository
            .findById(attemptId)
            .orElseThrow(() -> new IllegalStateException("Notification delivery attempt not found: " + attemptId));

        validateAttempt(delivery, attempt);

        if (result.successful()) finalizeSuccess(delivery, attempt, result, now);
        else finalizeFailure(delivery, attempt, result, now);
    }

    private void finalizeSuccess(
        NotificationDelivery delivery,
        NotificationDeliveryAttempt attempt,
        NotificationDeliveryResult result,
        Instant now
    ) {
        attempt.completeSuccessfully(now, result.transportReference());

        switch (delivery.getChannel()) {
            case EMAIL -> delivery.markAccepted(now);

            case WEB_SOCKET -> {
                if (delivery.getStatus() == NotificationDeliveryStatus.PROCESSING) {
                    delivery.markAwaitingAck(now.plus(acknowledgementTimeout));
                } else if (delivery.getStatus() != NotificationDeliveryStatus.RECEIVED) {
                    throw new IllegalStateException("Unexpected notification delivery status: " + delivery.getStatus());
                }
            }
            default -> throw new IllegalStateException("Unsupported notification channel: " + delivery.getChannel());
        }

        attemptRepository.save(attempt);
        deliveryRepository.save(delivery);
    }

    private void finalizeFailure(
        NotificationDelivery delivery,
        NotificationDeliveryAttempt attempt,
        NotificationDeliveryResult result,
        Instant now
    ) {
        if (delivery.getChannel() == NotificationChannel.WEB_SOCKET
            && delivery.getStatus() == NotificationDeliveryStatus.RECEIVED) {
            attempt.completeSuccessfully(now, null);

            attemptRepository.save(attempt);
            deliveryRepository.save(delivery);
            return;
        }


        attempt.markFailed(now, result.errorCode(), result.errorMessage());

        if (attempt.getAttemptNumber() >= maxAttempts) {
            delivery.markFailed(result.errorMessage());
        } else {
            delivery.scheduleRetry(now.plus(retryDelay), result.errorMessage());
        }

        attemptRepository.save(attempt);
        deliveryRepository.save(delivery);
    }

    private void validateAttempt(NotificationDelivery delivery, NotificationDeliveryAttempt attempt) {
        if (!delivery.getId().equals(attempt.getDeliveryId()))
            throw new IllegalStateException("The attempt does not belong to the specified delivery");

        if (delivery.getStatus() != NotificationDeliveryStatus.PROCESSING && delivery.getStatus() != NotificationDeliveryStatus.RECEIVED)
            throw new IllegalStateException("Notification delivery is not processing or already received: " + delivery.getId());

        if (attempt.getStatus() != NotificationDeliveryAttemptStatus.IN_PROGRESS)
            throw new IllegalStateException("Attempt is not in IN_PROGRESS status: " + attempt.getStatus());
    }


}
