package com.alex.unijourneybackend.modules.prerequisite.domain.exception;

import com.alex.unijourneybackend.common.domain.exception.BusinessException;
import com.alex.unijourneybackend.common.domain.exception.ErrorCode;

/** This course cannot be a prerequisite of that one (422). */
public class PrerequisiteNotAllowedException extends BusinessException {

    private static final long serialVersionUID = 1L;

    public PrerequisiteNotAllowedException(String message) {
        super(ErrorCode.PREREQUISITE_NOT_ALLOWED, message);
    }
}
