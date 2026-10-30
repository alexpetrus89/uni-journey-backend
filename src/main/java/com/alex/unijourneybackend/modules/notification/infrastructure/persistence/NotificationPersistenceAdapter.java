package com.alex.unijourneybackend.modules.notification.infrastructure.persistence;

import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.infrastructure.persistence.DataAccessGuard;
import com.alex.unijourneybackend.modules.notification.application.port.out.NotificationRepositoryPort;
import com.alex.unijourneybackend.modules.notification.domain.model.Notification;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

@Repository
@Transactional(readOnly = true)
public class NotificationPersistenceAdapter implements NotificationRepositoryPort {

    private static final String FIND_ERROR = "Database error while fetching notifications.";
    private static final String SAVE_ERROR = "Database error while saving notification.";

    private final NotificationJpaRepository repository;
    private final NotificationPersistenceMapper mapper;

    public NotificationPersistenceAdapter(NotificationJpaRepository repository, NotificationPersistenceMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    @SuppressWarnings("null")
    public Optional<Notification> findById(Long id) {
        return DataAccessGuard.call(FIND_ERROR, () -> repository.findById(id).map(mapper::toDomain));
    }

    @Override
    @SuppressWarnings("null")
    public List<Notification> findUnreadActiveByUserId(UserId userId, LocalDateTime now) {
        return DataAccessGuard.call(FIND_ERROR, () -> repository
            .findByUserIdAndReadFalseAndExpiresAtAfterOrderByCreatedAtDesc(userId.id(), now)
            .stream().map(mapper::toDomain).toList());
    }

    @Override
    @Transactional
    @SuppressWarnings("null")
    public Notification save(Notification notification) {
        return DataAccessGuard.call(SAVE_ERROR, () -> {
            NotificationJpaEntity entity = notification.getId() == null
                ? mapper.newEntity()
                : repository.findById(notification.getId()).orElseThrow(() -> new NoSuchElementException(
                    "Notification with id '%s' not found.".formatted(notification.getId())));
            mapper.copyInto(notification, entity);
            return mapper.toDomain(repository.saveAndFlush(entity));
        });
    }

    @Override
    @Transactional
    @SuppressWarnings("null")
    public Optional<Notification> saveIfNew(Notification notification) {
        return DataAccessGuard.call(SAVE_ERROR, () -> {
            // Controllo esplicito: il caso normale (evento riconsegnato) non deve generare un'eccezione,
            // perché un'eccezione del repository segna come rollback-only la transazione del chiamante.
            if (repository.existsByEventKeyAndUserId(notification.getEventKey(), notification.getUserId().id()))
                return Optional.<Notification>empty();

            NotificationJpaEntity entity = mapper.newEntity();
            mapper.copyInto(notification, entity);
            try {
                return Optional.of(mapper.toDomain(repository.saveAndFlush(entity)));
            } catch (DataIntegrityViolationException _) {
                // corsa tra due consumer: ha vinto il vincolo univoco
                return Optional.empty();
            }
        });
    }

    @Override
    @Transactional
    @SuppressWarnings("null")
    public int deleteExpiredBefore(LocalDateTime now) {
        return DataAccessGuard.call("Database error while cleaning expired notifications.",
            () -> repository.deleteExpired(now));
    }


}
