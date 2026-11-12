package com.alex.unijourneybackend.modules.notification.infrastructure.adapter;

import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.modules.notification.application.port.out.NotificationRecipientResolverPort;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

@Component
@Transactional(readOnly = true)
public class NotificationRecipientResolverAdapter
    implements NotificationRecipientResolverPort {

    private final UserRepositoryPort userRepository;

    public NotificationRecipientResolverAdapter(UserRepositoryPort userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public String resolveUsername(UUID userId) {

        UserId id = new UserId(userId);

        User user = userRepository
            .findById(id)
            .orElseThrow(() -> new IllegalStateException("Notification recipient not found: " + userId));

        return user.getUsername();
    }


}