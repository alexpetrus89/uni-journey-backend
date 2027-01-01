package com.alex.unijourneybackend.modules.student.domain.exception;

import com.alex.unijourneybackend.common.domain.exception.ErrorCode;
import com.alex.unijourneybackend.common.domain.exception.UniJourneyException;

public class ExternalDegreeRequiredException extends UniJourneyException {

    private static final long serialVersionUID = 1L;

    public ExternalDegreeRequiredException() {
        super(ErrorCode.EXTERNAL_DEGREE_REQUIRED, "To enrol in a master's degree course, declare the bachelor's degree you hold from another university.");
    }
}
