package com.alex.unijourneybackend.modules.notification.infrastructure.persistence;

import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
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
    public Optional<Notification> findById(Long id) {
        return DataAccessGuard.call(FIND_ERROR, () -> repository.findById(id).map(mapper::toDomain));
    }

    @Override
    public List<Notification> findAllByUserId(UserId userId) {
        return DataAccessGuard.call(FIND_ERROR, () ->
            repository.findByUserIdOrderByCreatedAtDesc(userId.id()).stream().map(mapper::toDomain).toList());
    }

    @Override
    public PageResult<Notification> findUnreadActiveByUserId(UserId userId, LocalDateTime now, PageQuery page) {
        return DataAccessGuard.call(FIND_ERROR, () -> {
            Page<NotificationJpaEntity> result = repository.findByUserIdAndReadFalseAndExpiresAtAfterOrderByCreatedAtDesc(
                userId.id(), now, PageRequest.of(page.page(), page.size()));
            return new PageResult<>(result.getContent().stream().map(mapper::toDomain).toList(), result.getTotalElements());
        });
    }

    @Override
    @Transactional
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
    public int deleteExpiredBefore(LocalDateTime now) {
        return DataAccessGuard.call("Database error while cleaning expired notifications.",
            () -> repository.deleteExpired(now));
    }


}
