package com.alex.unijourneybackend.modules.course.application;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.common.domain.exception.ConflictOfInterestException;
import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.application.port.out.ProfessorStudyPlanPort;
import com.alex.unijourneybackend.modules.course.application.service.CourseProfessorAssignment;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;

class CourseProfessorAssignmentTest {

    private static final CourseId COURSE = new CourseId(UUID.randomUUID());
    private static final ProfessorCode PROFESSOR = new ProfessorCode("PROF0001");

    private final CourseRepositoryPort courses = mock(CourseRepositoryPort.class);
    private final ProfessorStudyPlanPort studyPlans = mock(ProfessorStudyPlanPort.class);
    private final Course course = mock(Course.class);
    private final CourseProfessorAssignment assignment = new CourseProfessorAssignment(courses, studyPlans);

    @BeforeEach
    void setUp() {
        when(course.getName()).thenReturn("Fisica");
        when(courses.findById(COURSE)).thenReturn(Optional.of(course));
        when(courses.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void aProfessorCannotTeachACourseOfTheirOwnStudyPlan() {
        when(studyPlans.isInOwnStudyPlan(PROFESSOR, COURSE)).thenReturn(true);

        assertThatThrownBy(() -> assignment.assign(COURSE, PROFESSOR)).isInstanceOf(ConflictOfInterestException.class);
        verify(course, never()).assignProfessor(any());
        verify(courses, never()).save(any());
    }

    @Test
    void otherwiseTheProfessorIsAssigned() {
        when(studyPlans.isInOwnStudyPlan(PROFESSOR, COURSE)).thenReturn(false);

        assignment.assign(COURSE, PROFESSOR);

        verify(course).assignProfessor(PROFESSOR);
        verify(courses).save(course);
    }
}
