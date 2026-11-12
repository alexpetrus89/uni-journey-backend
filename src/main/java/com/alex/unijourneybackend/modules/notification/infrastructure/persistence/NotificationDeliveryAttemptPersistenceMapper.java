
package com.alex.unijourneybackend.modules.notification.infrastructure.persistence;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.notification.domain.model.NotificationDeliveryAttempt;

@Component
public class NotificationDeliveryAttemptPersistenceMapper {

    public NotificationDeliveryAttemptJpaEntity toEntity(NotificationDeliveryAttempt attempt) {
        NotificationDeliveryAttemptJpaEntity entity = new NotificationDeliveryAttemptJpaEntity();

        entity.updateFromDomain(attempt);

        return entity;
    }

    public NotificationDeliveryAttempt toDomain(NotificationDeliveryAttemptJpaEntity entity) {
        return NotificationDeliveryAttempt.restore(
            entity.getId(),
            entity.getDeliveryId(),
            entity.getAttemptNumber(),
            entity.getStartedAt(),
            entity.getCompletedAt(),
            entity.getStatus(),
            entity.getTransportReference(),
            entity.getErrorCode(),
            entity.getErrorMessage()
        );
    }


}
