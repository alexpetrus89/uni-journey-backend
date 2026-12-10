package com.alex.unijourneybackend.modules.document.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.modules.document.domain.model.AcademicYear;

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
}
