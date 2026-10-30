package com.alex.unijourneybackend.modules.notification.application.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.domain.exception.DataAccessServiceException;
import com.alex.unijourneybackend.modules.notification.application.port.out.NotificationRepositoryPort;
import com.alex.unijourneybackend.modules.notification.domain.model.Notification;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import com.alex.unijourneybackend.modules.user.domain.model.User;

@Service
public class NotificationServiceImpl implements NotificationService {

    private final NotificationRepositoryPort port;
    private final UserRepositoryPort userPort;
    private final Clock clock;

    public NotificationServiceImpl(NotificationRepositoryPort port, UserRepositoryPort userPort, Clock clock) {
        this.port = port;
        this.userPort = userPort;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Notification> getActiveNotifications(String username) {
        User user = findUser(username);
        return port.findUnreadActiveByUserId(
            Objects.requireNonNull(user.getId(), "User ID cannot be null"),
            Objects.requireNonNull(LocalDateTime.now(clock), "Current time cannot be null")
        );
    }

    @Override
    @Transactional
    @Retryable(retryFor = DataAccessServiceException.class, maxAttempts = 3, backoff = @Backoff(delay = 1000))
    public void markAsRead(Long notificationId, String username) {
        Objects.requireNonNull(notificationId, "Notification ID cannot be null");
        User user = findUser(username);

        Notification notification = port.findById(notificationId)
            // stesso messaggio per "non esiste" e "non è tua": a un non proprietario
            // non si conferma l'esistenza dell'id di un altro utente
            .filter(n -> n.belongsTo(user.getId()))
            .orElseThrow(() -> new NoSuchElementException("Notification with id '%s' not found.".formatted(notificationId)));

        notification.markAsRead();
        port.save(notification);
    }

    @Override
    @Transactional
    public int cleanExpiredNotifications() {
        return port.deleteExpiredBefore(Objects.requireNonNull(LocalDateTime.now(clock), "Current time cannot be null"));
    }

    private User findUser(String username) {
        return userPort.findByUsername(Objects.requireNonNull(username, "username cannot be null"))
            .orElseThrow(() -> new NoSuchElementException("User with username '%s' not found.".formatted(username)));
    }


}