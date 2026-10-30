package com.alex.unijourneybackend.modules.user.domain.exception;

import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

public class UserNotFoundException extends RuntimeException {

    public UserNotFoundException(UserId userId) {
        super("User not found: " + userId.toString());
    }

}
