package com.alex.unijourneybackend.modules.student.domain.valueobject;

import java.time.LocalDate;

import com.alex.unijourneybackend.common.domain.grade.GradeScale;
import com.alex.unijourneybackend.common.domain.guard.Guard;


/**
 * The degree awarded at the end of a career: date, final grade out of 110 and honours
 * ("110 e lode"), which only go with 110.
 */
public record Graduation(LocalDate date, int finalGrade, boolean honors) {

    public Graduation {
        Guard.notNull(date, "graduation date must not be null");
        GradeScale.DEGREE.requirePassing(finalGrade, honors);
    }


}
