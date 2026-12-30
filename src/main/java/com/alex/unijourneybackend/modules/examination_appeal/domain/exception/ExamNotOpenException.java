package com.alex.unijourneybackend.modules.examination_appeal.domain.exception;

import java.time.LocalDate;

import com.alex.unijourneybackend.common.domain.exception.ErrorCode;
import com.alex.unijourneybackend.common.domain.exception.UniJourneyException;

/** The appeal comes before the end of the lectures of its course, in the student's plan. */
public class ExamNotOpenException extends UniJourneyException {

    private static final long serialVersionUID = 1L;

    public ExamNotOpenException(LocalDate opensOn) {
        super(ErrorCode.EXAM_NOT_OPEN, "The student can sit this exam from " + opensOn + ", when the lectures of its semester are over.");
    }
}
