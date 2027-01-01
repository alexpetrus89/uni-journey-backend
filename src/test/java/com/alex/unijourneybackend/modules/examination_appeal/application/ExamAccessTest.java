package com.alex.unijourneybackend.modules.examination_appeal.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.modules.course.domain.enums.CourseType;
import com.alex.unijourneybackend.modules.course.domain.enums.MiurAcronymType;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.examination_appeal.application.support.ExamAccess;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.regulation.RegulationFixtures;

class ExamAccessTest {

    private final ExamAccess access = new ExamAccess(RegulationFixtures.directory(RegulationFixtures.initial(), RegulationFixtures.another(2027)));
    private final Course course = new Course(MiurAcronymType.values()[0], "fisica", CourseType.ING_MECCANICA, 6, true, 2,
        new ProfessorCode("PROF0001"), DegreeCourseId.newId());

    /** The course is of the second year and of the second semester: the lectures, and so their last day, are of a year later. */
    @Test
    void theCalendarIsThatOfTheYearInWhichTheLecturesAre() {
        assertThat(access.opensOn(LocalDate.of(2025, 10, 1), null, course, null)).isEqualTo(LocalDate.of(2027, 6, 12));
        assertThat(access.opensOn(LocalDate.of(2026, 10, 1), null, course, null)).as("2027/2028").isEqualTo(LocalDate.of(2028, 5, 29));
    }
}
