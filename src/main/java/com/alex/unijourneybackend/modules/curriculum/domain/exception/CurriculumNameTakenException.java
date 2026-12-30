package com.alex.unijourneybackend.modules.curriculum.domain.exception;

import com.alex.unijourneybackend.common.domain.exception.UniJourneyException;
import com.alex.unijourneybackend.common.domain.exception.ErrorCode;

/** Another curriculum, or draft, of the degree course has this name (409). */
public class CurriculumNameTakenException extends UniJourneyException {

    private static final long serialVersionUID = 1L;

    public CurriculumNameTakenException(String message) {
        super(ErrorCode.CURRICULUM_NAME_TAKEN, message);
    }
}
