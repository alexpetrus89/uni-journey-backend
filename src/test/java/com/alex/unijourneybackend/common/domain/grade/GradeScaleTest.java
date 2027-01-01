package com.alex.unijourneybackend.common.domain.grade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.alex.unijourneybackend.common.domain.exception.DomainValidationException;

class GradeScaleTest {

    @ParameterizedTest
    @CsvSource({ "EXAM,18,30", "DEGREE,66,110" })
    void aPassingGradeIsWithinTheScaleAndHonoursGoWithTheHighest(GradeScale scale, int min, int max) {
        assertThat(scale.isPassing(min - 1)).isFalse();
        assertThat(scale.isPassing(min)).isTrue();
        assertThat(scale.isPassing(max)).isTrue();
        assertThat(scale.isPassing(max + 1)).isFalse();
        assertThatCode(() -> scale.requirePassing(max, true)).doesNotThrowAnyException();
        assertThatThrownBy(() -> scale.requirePassing(max - 1, true)).isInstanceOf(DomainValidationException.class).hasMessageContaining("Honors");
        assertThatThrownBy(() -> scale.requirePassing(min - 1, false)).isInstanceOf(DomainValidationException.class)
            .hasMessageContaining("between " + min + " and " + max);
        assertThatCode(() -> scale.requireGrade(0, false)).doesNotThrowAnyException();
        assertThatThrownBy(() -> scale.requireGrade(max + 1, false)).isInstanceOf(DomainValidationException.class);
    }
}
