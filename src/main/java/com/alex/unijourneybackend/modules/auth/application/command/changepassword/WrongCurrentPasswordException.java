package com.alex.unijourneybackend.modules.auth.application.command.changepassword;

import com.alex.unijourneybackend.common.domain.exception.ErrorCode;
import com.alex.unijourneybackend.common.domain.exception.UniJourneyException;

public class WrongCurrentPasswordException extends UniJourneyException {

    private static final long serialVersionUID = 1L;

    public WrongCurrentPasswordException() {
        super(ErrorCode.CURRENT_PASSWORD_INVALID, ErrorCode.CURRENT_PASSWORD_INVALID.title());
    }
}
