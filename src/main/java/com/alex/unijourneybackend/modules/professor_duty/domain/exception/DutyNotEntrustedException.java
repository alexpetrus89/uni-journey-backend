package com.alex.unijourneybackend.modules.professor_duty.domain.exception;

import com.alex.unijourneybackend.common.domain.exception.BusinessException;
import com.alex.unijourneybackend.common.domain.exception.ErrorCode;

/** The professor does not hold the duty this action needs (403). */
public class DutyNotEntrustedException extends BusinessException {

    private static final long serialVersionUID = 1L;

    public DutyNotEntrustedException(String message) {
        super(ErrorCode.ACCESS_DENIED, message);
    }
}
