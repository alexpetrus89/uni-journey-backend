package com.alex.unijourneybackend.modules.notification.infrastructure.persistence;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.notification.domain.model.Notification;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

@Component
public class NotificationPersistenceMapper {

    public NotificationJpaEntity newEntity() { return new NotificationJpaEntity(); }

    public Notification toDomain(NotificationJpaEntity e) {
        return Notification.restore(
            e.getId(),
            new UserId(e.getUserId()),
            e.getType(),
            e.getMessage(),
            e.getEventKey(),
            e.getCreatedAt(),
            e.getExpiresAt(),
            e.isRead()
        );
    }

    public void copyInto(Notification n, NotificationJpaEntity e) {
        // destinatario, contenuto e scadenza non cambiano dopo la creazione
        if (e.getUserId() == null) {
            e.setUserId(n.getUserId().id());
            e.setType(n.getType());
            e.setMessage(n.getMessage());
            e.setEventKey(n.getEventKey());
            e.setCreatedAt(n.getCreatedAt());
            e.setExpiresAt(n.getExpiresAt());
        }
        e.setRead(n.isRead());
    }


}
