package com.alex.unijourneybackend.modules.notification.infrastructure.persistence;

import java.time.Instant;
import java.util.List;

public interface NotificationDeliveryJpaRepositoryCustom {

    List<NotificationDeliveryJpaEntity> findPendingForUpdate(Instant now, int batchSize);


}