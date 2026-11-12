package com.alex.unijourneybackend.modules.notification.infrastructure.persistence;

import java.time.Instant;
import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import org.springframework.stereotype.Repository;

@Repository
public class NotificationDeliveryJpaRepositoryCustomImpl
        implements NotificationDeliveryJpaRepositoryCustom {

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    @SuppressWarnings("unchecked")
    public List<NotificationDeliveryJpaEntity> findPendingForUpdate(Instant now, int batchSize) {

        if (batchSize <= 0)
            throw new IllegalArgumentException("Batch size must be greater than zero");

        return entityManager.createNativeQuery(
            """
                SELECT *
                FROM communication.notification_delivery
                WHERE status = 'PENDING' AND next_attempt_at <= :now
                ORDER BY next_attempt_at ASC, id ASC
                LIMIT :batchSize
                FOR UPDATE SKIP LOCKED
            """,
            NotificationDeliveryJpaEntity.class
        )
        .setParameter("now", now)
        .setParameter("batchSize", batchSize)
        .getResultList();
    }


}