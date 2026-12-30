package com.alex.unijourneybackend.modules.examination_appeal.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.MonthDay;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.alex.unijourneybackend.modules.examination_appeal.domain.service.LectureCalendar;

/** An exam opens the day after the lectures of its semester, in the year the course has in the plan. */
class LectureCalendarTest {

    private final LectureCalendar calendar = new LectureCalendar(MonthDay.of(1, 8), MonthDay.of(6, 11));

    @ParameterizedTest
    @CsvSource({
        // enrolled, year of the course, semester, exams from
        "2026-10-01, 1, 1, 2027-01-09",
        "2026-10-01, 1, 2, 2027-06-12",
        "2026-10-01, 2, 1, 2028-01-09",
        "2026-10-01, 3, 2, 2029-06-12",
        // the academic year of the enrollment counts, not its calendar year
        "2027-02-15, 1, 1, 2027-01-09",
        "2026-08-31, 1, 1, 2026-01-09",
        "2026-09-01, 1, 1, 2027-01-09",
    })
    void examsOpenAfterTheLectures(LocalDate enrolledOn, int year, int semester, LocalDate expected) {
        assertThat(calendar.examsOpenOn(enrolledOn, year, semester)).isEqualTo(expected);
    }

    /** A first semester may also end before Christmas: that day is in the first calendar year. */
    @Test
    void lecturesMayEndInTheFirstCalendarYear() {
        LectureCalendar early = new LectureCalendar(MonthDay.of(12, 18), MonthDay.of(5, 28));

        assertThat(early.examsOpenOn(LocalDate.of(2026, 10, 1), 1, 1)).isEqualTo(LocalDate.of(2026, 12, 19));
        assertThat(early.examsOpenOn(LocalDate.of(2026, 10, 1), 1, 2)).isEqualTo(LocalDate.of(2027, 5, 29));
    }

    @Test
    void semestersInTheWrongOrderAreRefused() {
        assertThatThrownBy(() -> new LectureCalendar(MonthDay.of(6, 11), MonthDay.of(1, 8))).hasMessageContaining("before the second");
    }
}
