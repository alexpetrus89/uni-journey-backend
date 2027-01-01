package com.alex.unijourneybackend.common.domain.time;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.Month;
import java.time.MonthDay;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.common.domain.exception.DomainValidationException;


class AcademicYearTest {

    @Test
    void startsOnTheFirstOfSeptember() {
        assertThat(AcademicYear.of(LocalDate.of(2026, 8, 31))).hasToString("2025/2026");
        assertThat(AcademicYear.of(LocalDate.of(2026, 9, 1))).hasToString("2026/2027");
    }

    @Test
    void countsTheYearOfCourseFromTheEnrollment() {
        AcademicYear enrolled = AcademicYear.of(LocalDate.of(2024, 10, 15));

        assertThat(AcademicYear.of(LocalDate.of(2025, 3, 1)).yearOfCourseSince(enrolled)).isEqualTo(1);
        assertThat(AcademicYear.of(LocalDate.of(2026, 12, 10)).yearOfCourseSince(enrolled)).isEqualTo(3);
    }

    @Test
    void aYearThatCannotBeCountedFromIsRefused() {
        assertThatThrownBy(() -> new AcademicYear(Integer.MAX_VALUE)).isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(() -> new AcademicYear(0)).isInstanceOf(DomainValidationException.class);
    }

    /** One for the whole JVM, as the time zone is: put back at the end. */
    @Test
    void aUniversityMayBeginInAnotherMonth() {
        try {
            AcademicYear.beginIn(Month.NOVEMBER);
            assertThat(AcademicYear.of(LocalDate.of(2026, 10, 31))).hasToString("2025/2026");
            assertThat(new AcademicYear(2026).lastDay()).isEqualTo(LocalDate.of(2027, 10, 31));
            assertThat(new AcademicYear(2026).dayOf(MonthDay.of(10, 5))).isEqualTo(LocalDate.of(2027, 10, 5));
        } finally {
            AcademicYear.beginIn(Month.SEPTEMBER);
        }
    }
}
