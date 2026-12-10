package com.alex.unijourneybackend.modules.student.domain;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.common.domain.exception.ConflictOfInterestException;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.student.domain.service.StudyPlanConflictOfInterest;

class StudyPlanConflictOfInterestTest {

    private static final ProfessorCode OWN = new ProfessorCode("PROF0001");
    private static final ProfessorCode OTHER = new ProfessorCode("PROF0002");

    private static Course course(String name, ProfessorCode professor) {
        Course course = mock(Course.class);
        when(course.getName()).thenReturn(name);
        when(course.getProfessorCode()).thenReturn(professor);
        when(course.isTaughtBy(any())).thenAnswer(call -> professor != null && professor.equals(call.getArgument(0)));
        return course;
    }

    @Test
    void aStudentWhoIsNotAProfessorHasNoConflict() {
        assertThatCode(() -> StudyPlanConflictOfInterest.checkPlan(Optional.empty(),
            List.of(course("Analisi 1", OWN)))).doesNotThrowAnyException();
    }

    @Test
    void thePlanCannotContainCoursesTheSamePersonTeaches() {
        List<Course> plan = List.of(course("Fisica", OWN), course("Analisi 1", OTHER), course("Algebra", OWN));

        assertThatThrownBy(() -> StudyPlanConflictOfInterest.checkPlan(Optional.of(OWN), plan))
            .isInstanceOf(ConflictOfInterestException.class)
            .hasMessageContaining("Algebra, Fisica")
            .hasMessageNotContaining("Analisi");
    }

    @Test
    void coursesTaughtByOthersOrByNobodyAreFine() {
        List<Course> plan = List.of(course("Analisi 1", OTHER), course("Seminario", null));

        assertThatCode(() -> StudyPlanConflictOfInterest.checkPlan(Optional.of(OWN), plan)).doesNotThrowAnyException();
    }

    @Test
    void aSwapCannotAddACourseTheStudentTeaches() {
        assertThatThrownBy(() -> StudyPlanConflictOfInterest.checkCourseToAdd(Optional.of(OWN), course("Fisica", OWN)))
            .isInstanceOf(ConflictOfInterestException.class);
        assertThatCode(() -> StudyPlanConflictOfInterest.checkCourseToAdd(Optional.of(OWN), course("Chimica", OTHER)))
            .doesNotThrowAnyException();
    }
}
