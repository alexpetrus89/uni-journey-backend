package com.alex.unijourneybackend.modules.regulation.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.MonthDay;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.alex.unijourneybackend.common.domain.exception.DomainValidationException;
import com.alex.unijourneybackend.common.domain.time.AcademicYear;
import com.alex.unijourneybackend.modules.degree_course.domain.enums.DegreeType;
import com.alex.unijourneybackend.modules.regulation.RegulationFixtures;
import com.alex.unijourneybackend.modules.regulation.domain.model.Regulation;

class RegulationTest {

    private final Regulation initial = RegulationFixtures.initial();
    private final Regulation next = RegulationFixtures.another(2028);

    @Test
    void aRegulationHoldsUntilTheNextOneBegins() {
        List<Regulation> all = List.of(next, initial);

        assertThat(Regulation.inForceIn(new AcademicYear(2027), all)).isEqualTo(initial);
        assertThat(Regulation.inForceIn(new AcademicYear(2028), all)).isEqualTo(next);
        assertThat(Regulation.inForceIn(new AcademicYear(2050), all)).isEqualTo(next);
        assertThat(Regulation.inForceIn(new AcademicYear(1990), all)).as("before the first one").isEqualTo(initial);
    }

    @Test
    void whoStartsFromASchoolDiplomaHasThresholdsForTheYear() {
        assertThat(initial.entryCfu(DegreeType.SINGLE_CYCLE)).containsEntry(2, 18).containsEntry(3, 42);
        assertThat(initial.entryCfu(DegreeType.BACHELOR)).containsEntry(2, 18).containsEntry(3, 42);
        assertThat(initial.entryCfu(DegreeType.MASTER)).isEmpty();
    }

    @Test
    void aFiveYearDegreeCourseHasItsOwnLimits() {
        assertThat(initial.maxExams(DegreeType.SINGLE_CYCLE)).isEqualTo(30);
        assertThat(next.maxExams(DegreeType.SINGLE_CYCLE)).isEqualTo(28);
        assertThat(next.freeChoiceCfu(DegreeType.SINGLE_CYCLE)).isEqualTo(10);
        assertThatThrownBy(() -> new Regulation(new AcademicYear(2028), MonthDay.of(1, 8), MonthDay.of(6, 11),
            18, 42, 6, 12, 8, 20, 12, 8, 31, true, 1)).isInstanceOf(DomainValidationException.class);
    }

    /** The limits of the law are not for the university to loosen. */
    @ParameterizedTest
    @CsvSource({
        "18, 42,  6, 12, 8, 21, 12, 1",   // exams of a bachelor
        "18, 42,  6, 12, 8, 20, 13, 1",   // exams of a master
        "18, 42,  6, 11, 8, 20, 12, 1",   // free choices of a bachelor
        "18, 42,  6, 12, 7, 20, 12, 1",   // free choices of a master
        "18, 18,  6, 12, 8, 20, 12, 1",   // the third year asks for more than the second
        " 0, 42,  6, 12, 8, 20, 12, 1",
        "18, 42, 31, 12, 8, 20, 12, 1",
        "18, 42,  6, 12, 8, 20, 12, 0"
    })
    void whatIsOutOfTheLimitsIsRefused(int second, int third, int tolerance, int freeBachelor, int freeMaster, int examsBachelor, int examsMaster, int validity) {
        assertThatThrownBy(() -> new Regulation(new AcademicYear(2028), MonthDay.of(1, 8), MonthDay.of(6, 11),
            second, third, tolerance, freeBachelor, freeMaster, examsBachelor, examsMaster, 8, 30, true, validity)).isInstanceOf(DomainValidationException.class);
    }

    @Test
    void theFirstSemesterEndsBeforeTheSecond() {
        assertThatThrownBy(() -> new Regulation(new AcademicYear(2028), MonthDay.of(6, 11), MonthDay.of(1, 8),
            18, 42, 6, 12, 8, 20, 12, 8, 30, true, 1)).hasMessageContaining("before");
    }

    @Test
    void aModuleCountsForTheYearsOfTheRegulation() {
        assertThat(initial.moduleValidThrough(new AcademicYear(2026))).isEqualTo(new AcademicYear(2026));
        assertThat(next.moduleValidThrough(new AcademicYear(2028))).isEqualTo(new AcademicYear(2029));
    }
}
