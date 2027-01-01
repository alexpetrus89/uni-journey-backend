package com.alex.unijourneybackend.common.domain.grade;

import com.alex.unijourneybackend.common.domain.guard.Guard;

/**
 * The scales of the Italian universities, the one place that knows their numbers: an exam is passed from 18 to 30, a degree is
 * awarded from 66 to 110, and the honours ("lode") go only with the highest grade. They are set by law and custom for every
 * Italian university (R.D. 1269/1938, art. 42 and following), so they are a type and not a setting of the regulation.
 */
public enum GradeScale {

    EXAM("Grade", GradeScale.EXAM_MIN, GradeScale.EXAM_MAX),
    DEGREE("Final grade", GradeScale.DEGREE_MIN, GradeScale.DEGREE_MAX);

    // constants, because annotations accept nothing else
    public static final int EXAM_MIN = 18;
    public static final int EXAM_MAX = 30;
    public static final int DEGREE_MIN = 66;
    public static final int DEGREE_MAX = 110;

    private final String name;
    private final int min;
    private final int max;

    GradeScale(String name, int min, int max) {
        this.name = name;
        this.min = min;
        this.max = max;
    }

    /** The lowest grade that passes. */
    public int min() { return min; }
    public int max() { return max; }

    public boolean isPassing(int grade) { return grade >= min && grade <= max; }

    /** Refuses what is not a passing grade of this scale, and honours with a grade that is not the highest. */
    public void requirePassing(int grade, boolean honours) {
        Guard.isTrue(isPassing(grade), "%s must be between %d and %d".formatted(name, min, max));
        requireHonours(grade, honours);
    }

    /** As {@link #requirePassing}, for a grade that may also be a failure: from 0 up. */
    public void requireGrade(int grade, boolean honours) {
        Guard.isTrue(grade >= 0 && grade <= max, "%s must be between 0 and %d".formatted(name, max));
        requireHonours(grade, honours);
    }

    private void requireHonours(int grade, boolean honours) {
        Guard.isTrue(!honours || grade == max, "Honors can only be awarded with the maximum grade");
    }
}
