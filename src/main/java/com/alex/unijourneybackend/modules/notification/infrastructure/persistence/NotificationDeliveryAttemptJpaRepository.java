
package com.alex.unijourneybackend.modules.notification.infrastructure.persistence;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationDeliveryAttemptJpaRepository
    extends JpaRepository<NotificationDeliveryAttemptJpaEntity, UUID> {

    List<NotificationDeliveryAttemptJpaEntity> findByDeliveryIdOrderByAttemptNumberAsc(UUID deliveryId);

    @Query("""
        SELECT COALESCE(MAX(a.attemptNumber), 0) + 1
        FROM NotificationDeliveryAttemptJpaEntity a
        WHERE a.deliveryId = :deliveryId
        """)
    int findNextAttemptNumber(@Param("deliveryId") UUID deliveryId);


}
