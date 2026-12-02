package com.alex.unijourneybackend.common.domain.exception;

import java.util.Map;

public class PasswordAlreadyUsedException extends UniJourneyException {

    private static final long serialVersionUID = 1L;

    private static final String MESSAGE = "Password already used";

    public PasswordAlreadyUsedException() {
        super(ErrorCode.PASSWORD_REUSED, MESSAGE, Map.of("password", MESSAGE), null);
    }


}
