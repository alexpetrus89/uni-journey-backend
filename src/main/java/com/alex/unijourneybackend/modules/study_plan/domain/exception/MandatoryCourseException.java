package com.alex.unijourneybackend.modules.study_plan.domain.exception;

import com.alex.unijourneybackend.common.domain.exception.BusinessException;
import com.alex.unijourneybackend.common.domain.exception.ErrorCode;

public class MandatoryCourseException extends BusinessException {

    private static final long serialVersionUID = 1L;

    public MandatoryCourseException(String courseName) {
        super(ErrorCode.MANDATORY_COURSE, "Course '%s' is mandatory and cannot be replaced.".formatted(courseName));
    }
}
