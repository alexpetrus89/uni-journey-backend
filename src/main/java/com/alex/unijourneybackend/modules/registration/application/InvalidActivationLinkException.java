package com.alex.unijourneybackend.modules.registration.application;

import java.io.Serial;

import com.alex.unijourneybackend.common.domain.exception.DomainValidationException;

/** 400: the activation link is unknown, already used or expired. */
public class InvalidActivationLinkException extends DomainValidationException {

    @Serial
    private static final long serialVersionUID = 1L;

    public InvalidActivationLinkException() {
        super("This activation link is invalid or has expired. Register again to get a new one.");
    }
}
