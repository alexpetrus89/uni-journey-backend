package com.alex.unijourneybackend.common.domain.exception;

import java.util.Map;

public class DuplicateUsernameException extends UniJourneyException {

    private static final long serialVersionUID = 1L;

    public DuplicateUsernameException(String username) {
        this(username, null);
    }

    public DuplicateUsernameException(String username, Throwable cause) {
        super(ErrorCode.USERNAME_TAKEN, message(username), Map.of("username", message(username)), cause);
    }

    private static String message(String username) {
        return "Username '" + username + "' is already taken by another user";
    }


}
