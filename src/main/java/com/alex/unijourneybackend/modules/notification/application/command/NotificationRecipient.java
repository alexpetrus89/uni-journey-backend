package com.alex.unijourneybackend.modules.notification.application.command;

import java.util.Objects;

import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

public record NotificationRecipient(UserId userId, String username) {

    public NotificationRecipient {
        Objects.requireNonNull(userId, "userId must not be null");

        if (username == null || username.isBlank())
            throw new IllegalArgumentException("username must not be blank");
    }

    public static NotificationRecipient from(User user) {
        Objects.requireNonNull(user, "user must not be null");

        return new NotificationRecipient(user.getId(), user.getUsername());
    }

    /**
     * The username is also the recipient email address.
     */
    public String emailAddress() {
        return username;
    }


}