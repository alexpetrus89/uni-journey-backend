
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
    public NotificationDeliveryAttempt save(NotificationDeliveryAttempt attempt) {

        // An attempt is inserted when it starts and updated when it ends: on the update the row is
        // usually already in this persistence context (finalization loads it), and persist() of a
        // second instance with the same id would throw EntityExistsException.
        NotificationDeliveryAttemptJpaEntity managed =
            entityManager.find(NotificationDeliveryAttemptJpaEntity.class, attempt.getId());
        NotificationDeliveryAttemptJpaEntity entity;
        if (managed == null) {
            entity = mapper.toEntity(attempt);
            entityManager.persist(entity);
        } else {
            managed.updateFromDomain(attempt);
            entity = managed;
        }
        entityManager.flush();

        return mapper.toDomain(entity);
    }

    @Override
    public Optional<NotificationDeliveryAttempt> findById(UUID id) {
        return repository
            .findById(id)
            .map(mapper::toDomain);
    }

    @Override
    public List<NotificationDeliveryAttempt> findByDeliveryIdOrderByAttemptNumber(UUID deliveryId) {

        return repository
            .findByDeliveryIdOrderByAttemptNumberAsc(deliveryId)
            .stream()
            .map(mapper::toDomain)
            .toList();
    }

    @Override
    public int getNextAttemptNumber(UUID deliveryId) {
        return repository.findNextAttemptNumber(deliveryId);
    }


}
