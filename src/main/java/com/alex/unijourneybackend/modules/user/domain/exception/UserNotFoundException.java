package com.alex.unijourneybackend.modules.user.domain.exception;

import java.io.Serial;

import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

public class UserNotFoundException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    public UserNotFoundException(UserId userId) {
        super("User not found: " + userId.toString());
    }


}
