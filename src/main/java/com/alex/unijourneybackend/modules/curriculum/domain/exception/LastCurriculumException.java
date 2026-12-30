package com.alex.unijourneybackend.modules.curriculum.domain.exception;

import com.alex.unijourneybackend.common.domain.exception.UniJourneyException;
import com.alex.unijourneybackend.common.domain.exception.ErrorCode;

/** Withdrawing the only curriculum still offered (409): who enrolls would find none. */
public class LastCurriculumException extends UniJourneyException {

    private static final long serialVersionUID = 1L;

    public LastCurriculumException(String message) {
        super(ErrorCode.LAST_CURRICULUM, message);
    }
}
