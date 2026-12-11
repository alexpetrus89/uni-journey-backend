package com.alex.unijourneybackend.modules.document.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.Objects;

/**
 * Averages of the exams of a career, as Italian universities print them: the arithmetic mean, the
 * mean weighted by CFU and the graduation base (weighted mean in 110ths). A grade "30 e lode"
 * counts as 30. Exams without CFU (a course that no longer exists) count only in the arithmetic mean.
 * Averages are null when there is no exam to average.
 */
public record GradeSummary(
    int examCount,
    int earnedCfu,
    BigDecimal arithmeticMean,
    BigDecimal weightedMean,
    BigDecimal graduationBase
) {

    public static final int MAX_GRADE = 30;
    private static final int MAX_FINAL_GRADE = 110;
    private static final int SCALE = 2;

    /** A passed exam: grade out of 30 and CFU of the course (null if unknown). */
    public record Grade(int value, Integer cfu) {
        public Grade {
            if (value < 18 || value > MAX_GRADE) throw new IllegalArgumentException("grade must be between 18 and 30");
            if (cfu != null && cfu <= 0) throw new IllegalArgumentException("cfu must be positive");
        }
    }

    public static GradeSummary of(Collection<Grade> grades) {
        Objects.requireNonNull(grades, "grades must not be null");
        int count = grades.size();
        int sum = grades.stream().mapToInt(g -> g.value()).sum();
        int cfu = grades.stream().filter(g -> g.cfu() != null).mapToInt(g -> g.cfu()).sum();
        int weightedSum = grades.stream().filter(g -> g.cfu() != null).mapToInt(g -> g.value() * g.cfu()).sum();

        BigDecimal arithmetic = count == 0 ? null : divide(sum, count);
        BigDecimal weighted = cfu == 0 ? null : divide(weightedSum, cfu);
        BigDecimal base = cfu == 0 ? null
            : BigDecimal.valueOf((long) weightedSum * MAX_FINAL_GRADE)
                .divide(BigDecimal.valueOf((long) cfu * MAX_GRADE), SCALE, RoundingMode.HALF_UP);
        return new GradeSummary(count, cfu, arithmetic, weighted, base);
    }

    private static BigDecimal divide(int dividend, int divisor) {
        return BigDecimal.valueOf(dividend).divide(BigDecimal.valueOf(divisor), SCALE, RoundingMode.HALF_UP);
    }
}
