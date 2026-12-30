package com.alex.unijourneybackend.modules.examination_appeal.domain.exception;

import java.util.List;

import com.alex.unijourneybackend.common.domain.exception.ErrorCode;
import com.alex.unijourneybackend.common.domain.exception.UniJourneyException;

/** Other exams come before this one and are not in the student's booklet yet. */
public class PrerequisitesMissingException extends UniJourneyException {

    private static final long serialVersionUID = 1L;

    /** @param courses the names of the courses to pass first */
    public PrerequisitesMissingException(List<String> courses) {
        super(ErrorCode.PREREQUISITES_MISSING, "To book this exam the student must first pass: " + String.join(", ", courses) + ".");
    }
}
