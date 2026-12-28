package com.alex.unijourneybackend.modules.course.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.common.domain.exception.ConflictOfInterestException;
import com.alex.unijourneybackend.common.events.domain.model.DomainEvent;
import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.application.port.out.ProfessorStudyPlanPort;
import com.alex.unijourneybackend.modules.course.application.service.CourseProfessorAssignment;
import com.alex.unijourneybackend.modules.course.domain.event.CourseProfessorChangedEvent;
import com.alex.unijourneybackend.modules.course.domain.event.CourseProfessorChangedEvent.Role;
import com.alex.unijourneybackend.modules.course.domain.enums.CourseType;
import com.alex.unijourneybackend.modules.course.domain.enums.MiurAcronymType;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.model.CourseModule;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseModuleId;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorRepositoryPort;
import com.alex.unijourneybackend.modules.professor.domain.model.Professor;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

class CourseProfessorAssignmentTest {

    private static final ProfessorCode OLD = new ProfessorCode("PROF0001");
    private static final ProfessorCode NEW = new ProfessorCode("PROF0002");

    private static final UserId OLD_ACCOUNT = UserId.newId();
    private static final UserId NEW_ACCOUNT = UserId.newId();

    private final CourseRepositoryPort courses = mock(CourseRepositoryPort.class);
    private final ProfessorRepositoryPort professors = mock(ProfessorRepositoryPort.class);
    private final ProfessorStudyPlanPort studyPlans = mock(ProfessorStudyPlanPort.class);
    private final List<DomainEvent> published = new ArrayList<>();
    private final CourseProfessorAssignment assignment = new CourseProfessorAssignment(courses, professors, studyPlans, published::addAll);

    private final Course course = new Course(MiurAcronymType.values()[0], "Tecnologia", CourseType.values()[0], 12, true, 2, OLD, DegreeCourseId.newId());
    private final CourseModule first = CourseModule.create(1, "Tecnologia meccanica", 6, OLD);
    private final CourseModule second = CourseModule.create(2, "Tecnologia dei materiali", 6, null);

    @BeforeEach
    void setUp() {
        when(courses.findById(course.getId())).thenReturn(Optional.of(course));
        when(courses.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(professors.findByProfessorCode(NEW)).thenReturn(Optional.of(new Professor(NEW_ACCOUNT, NEW)));
        when(professors.findByProfessorCode(OLD)).thenReturn(Optional.of(new Professor(OLD_ACCOUNT, OLD)));
    }

    @Test
    void theNewProfessorTakesTheCourse() {
        assignment.assign(course.getId(), null, NEW);

        assertThat(course.getProfessorCode()).isEqualTo(NEW);
        verify(courses).save(course);
    }

    @Test
    void theProfessorWhoLeavesAndTheOneWhoArrivesAreToldWithOneEvent() {
        assignment.assign(course.getId(), null, NEW);

        assertThat(published).singleElement().isInstanceOfSatisfying(CourseProfessorChangedEvent.class, event -> {
            assertThat(event.role()).isEqualTo(Role.TEACHER);
            assertThat(event.courseName()).isEqualTo("Tecnologia");
            assertThat(event.previousProfessorId()).isEqualTo(OLD_ACCOUNT.id());
            assertThat(event.newProfessorId()).isEqualTo(NEW_ACCOUNT.id());
        });
    }

    @Test
    void theEventTellsAModuleFromTheCoordination() {
        course.defineModules(List.of(first, second));

        assignment.assign(course.getId(), second.id(), NEW);
        assignment.assign(course.getId(), null, null);

        assertThat(published).map(CourseProfessorChangedEvent.class::cast)
            .extracting(e -> e.role(), e -> e.moduleName(), e -> e.previousProfessorId(), e -> e.newProfessorId())
            .containsExactly(
                tuple(Role.MODULE, "Tecnologia dei materiali", null, NEW_ACCOUNT.id()),
                tuple(Role.COORDINATOR, null, OLD_ACCOUNT.id(), null));
    }

    @Test
    void nobodyIsToldWhenNothingChangesOrThePreviousProfileIsGone() {
        assignment.assign(course.getId(), null, OLD);
        when(professors.findByProfessorCode(OLD)).thenReturn(Optional.empty());
        assignment.assign(course.getId(), null, null);

        assertThat(published).isEmpty();
    }

    @Test
    void aCourseMayBeLeftWithoutProfessor() {
        assignment.assign(course.getId(), null, null);

        assertThat(course.getProfessorCode()).isNull();
        verify(courses).save(course);
    }

    @Test
    void aModuleChangesProfessorAloneLeavingTheOtherModulesAndTheCoordinator() {
        course.defineModules(List.of(first, second));

        assignment.assign(course.getId(), second.id(), NEW);

        assertThat(course.getModules()).extracting(CourseModule::professorCode).containsExactly(OLD, NEW);
        assertThat(course.getProfessorCode()).isEqualTo(OLD);
        assertThat(course.isTaughtBy(NEW)).isTrue();
    }

    @Test
    void aProfessorCannotTeachACourseOfTheirOwnStudyPlanNorAModuleOfIt() {
        course.defineModules(List.of(first, second));
        when(studyPlans.isInOwnStudyPlan(NEW, course.getId())).thenReturn(true);

        assertThatThrownBy(() -> assignment.assign(course.getId(), null, NEW)).isInstanceOf(ConflictOfInterestException.class);
        assertThatThrownBy(() -> assignment.assign(course.getId(), second.id(), NEW)).isInstanceOf(ConflictOfInterestException.class);

        assertThat(course.isTaughtBy(NEW)).isFalse();
        verify(courses, never()).save(any());
    }

    @Test
    void anUnknownOrRemovedProfessorIsRefused() {
        when(professors.findByProfessorCode(NEW)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> assignment.assign(course.getId(), null, NEW)).isInstanceOf(NoSuchElementException.class);
        verify(courses, never()).save(any());
    }

    @Test
    void aModuleOfAnotherCourseIsRefused() {
        assertThatThrownBy(() -> assignment.assign(course.getId(), CourseModuleId.newId(), NEW)).isInstanceOf(NoSuchElementException.class);
        verify(courses, never()).save(any());
    }
}
