
package com.alex.unijourneybackend.modules.notification.infrastructure.persistence;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.notification.domain.model.NotificationDelivery;

@Component
public class NotificationDeliveryPersistenceMapper {

    public NotificationDeliveryJpaEntity toEntity(NotificationDelivery delivery) {
        NotificationDeliveryJpaEntity entity = new NotificationDeliveryJpaEntity();

        entity.updateFromDomain(delivery);

        return entity;
    }

    public NotificationDelivery toDomain(NotificationDeliveryJpaEntity entity) {
        return NotificationDelivery.restore(
            entity.getId(),
            entity.getNotificationId(),
            entity.getEventId(),
            entity.getChannel(),
            entity.getRecipientUserId(),
            entity.getRecipientEmail(),
            entity.getRecipientKey(),
            entity.getSubject(),
            entity.getMessage(),
            entity.getStatus(),
            entity.getCreatedAt(),
            entity.getNextAttemptAt(),
            entity.getLastAttemptAt(),
            entity.getAcceptedAt(),
            entity.getReceivedAt(),
            entity.getLastError(),
            entity.getVersion()
        );
    }


}
