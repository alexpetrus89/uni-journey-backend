package com.alex.unijourneybackend.modules.curriculum.domain.exception;

import com.alex.unijourneybackend.common.domain.exception.BusinessException;
import com.alex.unijourneybackend.common.domain.exception.ErrorCode;

/** Publishing a draft that breaks a rule (422). */
public class CurriculumNotReadyException extends BusinessException {

    private static final long serialVersionUID = 1L;

    public CurriculumNotReadyException(String message) {
        super(ErrorCode.CURRICULUM_NOT_READY, message);
    }
}
