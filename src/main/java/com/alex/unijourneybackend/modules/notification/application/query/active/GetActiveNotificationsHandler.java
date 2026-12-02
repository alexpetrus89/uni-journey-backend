package com.alex.unijourneybackend.modules.notification.application.query.active;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.NoSuchElementException;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.modules.notification.application.port.out.NotificationRepositoryPort;
import com.alex.unijourneybackend.modules.notification.domain.model.Notification;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import com.alex.unijourneybackend.modules.user.domain.model.User;

@Service
public class GetActiveNotificationsHandler implements QueryHandler<GetActiveNotificationsQuery, PageResult<Notification>> {

    private final NotificationRepositoryPort port;
    private final UserRepositoryPort userPort;
    private final Clock clock;

    public GetActiveNotificationsHandler(NotificationRepositoryPort port, UserRepositoryPort userPort, Clock clock) {
        this.port = port;
        this.userPort = userPort;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<Notification> handle(GetActiveNotificationsQuery query) {
        String username = Objects.requireNonNull(query.username(), "username cannot be null");
        User user = userPort
            .findByUsername(username)
            .orElseThrow(() -> new NoSuchElementException("User with username '%s' not found.".formatted(username)));

        return port.findUnreadActiveByUserId(
            Objects.requireNonNull(user.getId(), "User ID cannot be null"),
            Objects.requireNonNull(LocalDateTime.now(clock), "Current time cannot be null"),
            query.page()
        );
    }


}
