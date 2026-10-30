package com.alex.unijourneybackend.common.domain.exception;


public class PasswordAlreadyUsedException extends BusinessException {

    public PasswordAlreadyUsedException() {
        super("Password already used");
    }

}