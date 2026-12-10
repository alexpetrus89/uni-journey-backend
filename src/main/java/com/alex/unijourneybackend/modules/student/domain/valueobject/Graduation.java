package com.alex.unijourneybackend.modules.student.domain.valueobject;

import java.time.LocalDate;

import com.alex.unijourneybackend.common.domain.guard.Guard;


/**
 * The degree awarded at the end of a career: date, final grade out of 110 and honours
 * ("110 e lode"), which only go with 110.
 */
public record Graduation(LocalDate date, int finalGrade, boolean honors) {

    public static final int MIN_FINAL_GRADE = 66;
    public static final int MAX_FINAL_GRADE = 110;

    public Graduation {
        Guard.notNull(date, "graduation date must not be null");
        Guard.isTrue(finalGrade >= MIN_FINAL_GRADE && finalGrade <= MAX_FINAL_GRADE,
            "final grade must be between " + MIN_FINAL_GRADE + " and " + MAX_FINAL_GRADE);
        Guard.isTrue(!honors || finalGrade == MAX_FINAL_GRADE, "Honours can only be awarded with " + MAX_FINAL_GRADE);
    }


}
