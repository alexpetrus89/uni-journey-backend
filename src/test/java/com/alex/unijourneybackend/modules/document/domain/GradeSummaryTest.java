package com.alex.unijourneybackend.modules.document.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.modules.document.domain.model.GradeSummary;
import com.alex.unijourneybackend.modules.document.domain.model.GradeSummary.Grade;

class GradeSummaryTest {

    @Test
    void weightsTheMeanByCfuAndConvertsItTo110ths() {
        // 30*12 + 24*6 + 27*9 = 747 over 27 CFU = 27.666.. -> 27.67; base 747*110/(27*30) = 101.44
        GradeSummary summary = GradeSummary.of(List.of(new Grade(30, 12), new Grade(24, 6), new Grade(27, 9)));

        assertThat(summary.examCount()).isEqualTo(3);
        assertThat(summary.earnedCfu()).isEqualTo(27);
        assertThat(summary.arithmeticMean()).isEqualByComparingTo(new BigDecimal("27.00"));
        assertThat(summary.weightedMean()).isEqualByComparingTo(new BigDecimal("27.67"));
        assertThat(summary.graduationBase()).isEqualByComparingTo(new BigDecimal("101.44"));
    }

    @Test
    void examsWithoutCfuCountOnlyInTheArithmeticMean() {
        GradeSummary summary = GradeSummary.of(List.of(new Grade(18, null), new Grade(30, 6)));

        assertThat(summary.arithmeticMean()).isEqualByComparingTo(new BigDecimal("24.00"));
        assertThat(summary.weightedMean()).isEqualByComparingTo(new BigDecimal("30.00"));
        assertThat(summary.earnedCfu()).isEqualTo(6);
    }

    @Test
    void noExamsMeansNoAverages() {
        GradeSummary summary = GradeSummary.of(List.of());

        assertThat(summary.examCount()).isZero();
        assertThat(summary.arithmeticMean()).isNull();
        assertThat(summary.weightedMean()).isNull();
        assertThat(summary.graduationBase()).isNull();
    }

    @Test
    void rejectsFailingGrades() {
        assertThatThrownBy(() -> new Grade(17, 6)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Grade(31, 6)).isInstanceOf(IllegalArgumentException.class);
    }
}
