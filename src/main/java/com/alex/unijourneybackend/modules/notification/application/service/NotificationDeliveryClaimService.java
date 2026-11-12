
package com.alex.unijourneybackend.modules.notification.application.service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.modules.notification.application.dto.ClaimedNotificationDelivery;
import com.alex.unijourneybackend.modules.notification.application.port.out.NotificationDeliveryAttemptRepositoryPort;
import com.alex.unijourneybackend.modules.notification.application.port.out.NotificationDeliveryRepositoryPort;
import com.alex.unijourneybackend.modules.notification.domain.model.NotificationDelivery;
import com.alex.unijourneybackend.modules.notification.domain.model.NotificationDeliveryAttempt;

@Service
public class NotificationDeliveryClaimService {

    private final NotificationDeliveryRepositoryPort deliveryRepository;
    private final NotificationDeliveryAttemptRepositoryPort attemptRepository;

    public NotificationDeliveryClaimService(
        NotificationDeliveryRepositoryPort deliveryRepository,
        NotificationDeliveryAttemptRepositoryPort attemptRepository
    ) {
        this.deliveryRepository = deliveryRepository;
        this.attemptRepository = attemptRepository;
    }

    @Transactional
    public List<ClaimedNotificationDelivery> claim(Instant now, int batchSize) {

        Objects.requireNonNull(now, "Current instant is required");

        if (batchSize <= 0)
            throw new IllegalArgumentException("Batch size must be greater than zero");

        List<NotificationDelivery> deliveries = deliveryRepository.findPendingForUpdate(Objects.requireNonNull(now), batchSize);

        List<ClaimedNotificationDelivery> claimed = new ArrayList<>(deliveries.size());

        for (NotificationDelivery delivery : deliveries) {

            delivery.startProcessing(now);

            NotificationDelivery savedDelivery = deliveryRepository.save(delivery);

            int attemptNumber = attemptRepository.getNextAttemptNumber(Objects.requireNonNull(delivery.getId(), "Delivery ID cannot be null"));

            Objects.requireNonNull(attemptNumber, "Attempt number cannot be null");

            NotificationDeliveryAttempt attempt =
                NotificationDeliveryAttempt.start(UUID.randomUUID(), delivery.getId(), attemptNumber, now);

            NotificationDeliveryAttempt savedAttempt = attemptRepository.save(Objects.requireNonNull(attempt, "Attempt cannot be null"));

            claimed.add(new ClaimedNotificationDelivery(savedDelivery, savedAttempt));
        }

        return List.copyOf(claimed);
    }


}
