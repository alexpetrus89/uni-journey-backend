
package com.alex.unijourneybackend.modules.notification.infrastructure.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.modules.notification.application.port.out.NotificationDeliveryAttemptRepositoryPort;
import com.alex.unijourneybackend.modules.notification.domain.model.NotificationDeliveryAttempt;

import jakarta.persistence.EntityManager;

@Component
@Transactional(readOnly = true)
public class NotificationDeliveryAttemptPersistenceAdapter
    implements NotificationDeliveryAttemptRepositoryPort {

    private final NotificationDeliveryAttemptJpaRepository repository;
    private final NotificationDeliveryAttemptPersistenceMapper mapper;
    private final EntityManager entityManager;

    public NotificationDeliveryAttemptPersistenceAdapter(
        NotificationDeliveryAttemptJpaRepository repository,
        NotificationDeliveryAttemptPersistenceMapper mapper,
        EntityManager entityManager
    ) {
        this.repository = repository;
        this.mapper = mapper;
        this.entityManager = entityManager;
    }

    @Override
    @Transactional
    @SuppressWarnings("null")
    public NotificationDeliveryAttempt save(NotificationDeliveryAttempt attempt) {

        NotificationDeliveryAttemptJpaEntity entity = mapper.toEntity(attempt);

        entityManager.persist(entity);
        entityManager.flush();

        return mapper.toDomain(entity);
    }

    @Override
    @SuppressWarnings("null")
    public Optional<NotificationDeliveryAttempt> findById(UUID id) {
        return repository
            .findById(id)
            .map(mapper::toDomain);
    }

    @Override
    @SuppressWarnings("null")
    public List<NotificationDeliveryAttempt> findByDeliveryIdOrderByAttemptNumber(UUID deliveryId) {

        return repository
            .findByDeliveryIdOrderByAttemptNumberAsc(deliveryId)
            .stream()
            .map(mapper::toDomain)
            .toList();
    }

    @Override
    @SuppressWarnings("null")
    public int getNextAttemptNumber(UUID deliveryId) {
        return repository.findNextAttemptNumber(deliveryId);
    }


}
