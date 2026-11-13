
package com.alex.unijourneybackend.modules.notification.infrastructure.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.modules.notification.application.port.out.NotificationDeliveryRepositoryPort;
import com.alex.unijourneybackend.modules.notification.domain.model.NotificationChannel;
import com.alex.unijourneybackend.modules.notification.domain.model.NotificationDelivery;

import jakarta.persistence.OptimisticLockException;

@Repository
@Transactional(readOnly = true)
public class NotificationDeliveryPersistenceAdapter
    implements NotificationDeliveryRepositoryPort {

    private final NotificationDeliveryJpaRepository repository;
    private final NotificationDeliveryPersistenceMapper mapper;

    public NotificationDeliveryPersistenceAdapter(
        NotificationDeliveryJpaRepository repository,
        NotificationDeliveryPersistenceMapper mapper
    ) {
        this.repository = repository;
        this.mapper = mapper;
    }


    @Override
    @Transactional
    @SuppressWarnings("null")
    public NotificationDelivery save(NotificationDelivery delivery) {

        NotificationDeliveryJpaEntity entity = repository
            .findById(delivery.getId())
            .orElseThrow(() -> new IllegalStateException("Notification delivery not found: " + delivery.getId()));

        if (entity.getVersion() != delivery.getVersion())
            throw new OptimisticLockException("Stale notification delivery: " + delivery.getId());

        entity.updateFromDomain(delivery);

        repository.flush();

        return mapper.toDomain(entity);
    }


    @Override
    @Transactional
    @SuppressWarnings("null")
    public Optional<NotificationDelivery> saveIfNew(NotificationDelivery delivery) {
        int inserted = repository.insertIfAbsent(
            delivery.getId(),
            delivery.getNotificationId(),
            delivery.getEventId(),
            delivery.getChannel().name(),
            delivery.getRecipientUserId(),
            delivery.getRecipientEmail(),
            delivery.getRecipientKey(),
            delivery.getSubject(),
            delivery.getMessage(),
            delivery.getStatus().name(),
            delivery.getCreatedAt(),
            delivery.getNextAttemptAt(),
            delivery.getLastAttemptAt(),
            delivery.getAcceptedAt(),
            delivery.getReceivedAt(),
            delivery.getLastError()
        );

        if (inserted == 0) return Optional.empty();

        return Optional.of(delivery);
    }

    @Override
    @SuppressWarnings("null")
    public Optional<NotificationDelivery> findById(UUID id) {
        return repository.findById(id).map(mapper::toDomain);
    }


    @Override
    @SuppressWarnings("null")
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<NotificationDelivery> findByIdForUpdate(UUID id) {
        return repository
            .findByIdForUpdate(id)
            .map(mapper::toDomain);
    }

    @Override
    @SuppressWarnings("null")
    public Optional<NotificationDelivery> findByEventIdAndRecipientKeyAndChannel(
        UUID eventId,
        String recipientKey,
        NotificationChannel channel
    ) {
        return repository
            .findByEventIdAndRecipientKeyAndChannel(eventId, recipientKey, channel)
            .map(mapper::toDomain);
    }

    @Override
    @SuppressWarnings("null")
    public boolean existsByEventIdAndRecipientKeyAndChannel(
        UUID eventId,
        String recipientKey,
        NotificationChannel channel
    ) {
        return repository
            .existsByEventIdAndRecipientKeyAndChannel(eventId, recipientKey, channel);
    }

    @Override
    @SuppressWarnings("null")
    public List<NotificationDelivery> findPendingBefore(Instant now) {
        return repository
            .findPendingBefore(now)
            .stream()
            .map(mapper::toDomain)
            .toList();
    }

    @Override
    @SuppressWarnings("null")
    @Transactional(propagation = Propagation.MANDATORY)
    public List<NotificationDelivery> findPendingForUpdate(Instant now, int batchSize) {

        return repository
            .findPendingForUpdate(now, batchSize)
            .stream()
            .map(mapper::toDomain)
            .toList();
    }


}
