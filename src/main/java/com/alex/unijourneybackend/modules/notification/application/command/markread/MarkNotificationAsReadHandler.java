package com.alex.unijourneybackend.modules.notification.application.command.markread;

import java.util.NoSuchElementException;
import java.util.Objects;

import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.domain.exception.DataAccessServiceException;
import com.alex.unijourneybackend.modules.notification.application.port.out.NotificationRepositoryPort;
import com.alex.unijourneybackend.modules.notification.domain.model.Notification;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import com.alex.unijourneybackend.modules.user.domain.model.User;

@Service
public class MarkNotificationAsReadHandler implements CommandHandler<MarkNotificationAsReadCommand, Void> {

    private final NotificationRepositoryPort port;
    private final UserRepositoryPort userPort;

    public MarkNotificationAsReadHandler(NotificationRepositoryPort port, UserRepositoryPort userPort) {
        this.port = port;
        this.userPort = userPort;
    }

    @Override
    @Transactional
    @Retryable(retryFor = DataAccessServiceException.class, maxAttempts = 3, backoff = @Backoff(delay = 1000))
    public Void handle(MarkNotificationAsReadCommand command) {
        Long notificationId = Objects.requireNonNull(command.notificationId(), "Notification ID cannot be null");
        String username = Objects.requireNonNull(command.username(), "username cannot be null");

        User user = userPort
            .findByUsername(username)
            .orElseThrow(() -> new NoSuchElementException("User with username '%s' not found.".formatted(username)));

        Notification notification = port.findById(notificationId)
            // stesso messaggio per "non esiste" e "non è tua": a un non proprietario
            // non si conferma l'esistenza dell'id di un altro utente
            .filter(n -> n.belongsTo(user.getId()))
            .orElseThrow(() -> new NoSuchElementException("Notification with id '%s' not found.".formatted(notificationId)));

        notification.markAsRead();
        port.save(notification);
        return null;
    }


}
