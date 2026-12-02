package com.alex.unijourneybackend.modules.notification.application.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.modules.notification.application.port.out.NotificationRepositoryPort;

@Service
public class NotificationServiceImpl implements NotificationService {

    private final NotificationRepositoryPort port;
    private final Clock clock;

    public NotificationServiceImpl(NotificationRepositoryPort port, Clock clock) {
        this.port = port;
        this.clock = clock;
    }

    @Override
    @Transactional
    public int cleanExpiredNotifications() {
        return port.deleteExpiredBefore(Objects.requireNonNull(LocalDateTime.now(clock), "Current time cannot be null"));
    }


}
