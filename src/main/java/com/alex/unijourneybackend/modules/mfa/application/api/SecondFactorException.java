package com.alex.unijourneybackend.modules.mfa.application.api;

import com.alex.unijourneybackend.common.domain.exception.ErrorCode;
import com.alex.unijourneybackend.common.domain.exception.UniJourneyException;

/** A second factor missing, wrong or blocked; the {@link ErrorCode} says which. */
public class SecondFactorException extends UniJourneyException {

    private static final long serialVersionUID = 1L;

    public SecondFactorException(ErrorCode code) {
        super(code, code.title());
    }
}
