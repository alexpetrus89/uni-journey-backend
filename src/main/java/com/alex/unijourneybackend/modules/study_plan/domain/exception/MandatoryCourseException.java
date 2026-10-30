package com.alex.unijourneybackend.modules.study_plan.domain.exception;

import com.alex.unijourneybackend.common.domain.exception.BusinessException;

public class MandatoryCourseException extends BusinessException {
    public MandatoryCourseException(String courseName) {
        super("Course '%s' is mandatory and cannot be replaced.".formatted(courseName));
    }
}