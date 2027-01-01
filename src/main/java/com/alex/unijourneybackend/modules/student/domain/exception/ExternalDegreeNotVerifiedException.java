package com.alex.unijourneybackend.modules.student.domain.exception;

import com.alex.unijourneybackend.common.domain.exception.ErrorCode;
import com.alex.unijourneybackend.common.domain.exception.UniJourneyException;

public class ExternalDegreeNotVerifiedException extends UniJourneyException {

    private static final long serialVersionUID = 1L;

    public ExternalDegreeNotVerifiedException() {
        super(ErrorCode.EXTERNAL_DEGREE_NOT_VERIFIED, "The degree of the other university has not been verified yet.");
    }
}
