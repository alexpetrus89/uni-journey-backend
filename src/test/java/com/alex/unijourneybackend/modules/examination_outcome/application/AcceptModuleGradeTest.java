package com.alex.unijourneybackend.modules.examination_outcome.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.common.events.application.port.out.DomainEventPublisher;
import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.enums.CourseType;
import com.alex.unijourneybackend.modules.course.domain.enums.MiurAcronymType;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.model.CourseModule;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.examination.application.port.out.ExaminationRepositoryPort;
import com.alex.unijourneybackend.modules.examination.application.port.out.ModuleResultRepositoryPort;
import com.alex.unijourneybackend.modules.examination.application.readmodel.BookletEntryViewAssembler;
import com.alex.unijourneybackend.modules.examination.domain.model.Examination;
import com.alex.unijourneybackend.modules.examination.domain.model.ModuleResult;
import com.alex.unijourneybackend.modules.examination_appeal.application.port.out.ExaminationAppealRepositoryPort;
import com.alex.unijourneybackend.modules.examination_appeal.domain.model.ExaminationAppeal;
import com.alex.unijourneybackend.modules.examination_outcome.application.command.acceptgrade.AcceptGradeCommand;
import com.alex.unijourneybackend.modules.examination_outcome.application.command.acceptgrade.AcceptGradeHandler;
import com.alex.unijourneybackend.modules.examination_outcome.application.port.out.ExaminationOutcomeRepositoryPort;
import com.alex.unijourneybackend.modules.examination_outcome.application.readmodel.GradeAcceptanceView;
import com.alex.unijourneybackend.modules.examination_outcome.domain.model.ExaminationOutcome;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.regulation.RegulationFixtures;
import com.alex.unijourneybackend.modules.regulation.domain.model.Regulation;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.model.StudyPlan;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** Accepting the grade of a module: a module result, and the course once every module is passed. */
class AcceptModuleGradeTest {

    private static final String USERNAME = "student@example.com";
    private static final Register REGISTER = new Register("100004");
    private static final LocalDate FIRST_DAY = LocalDate.of(2027, 1, 20);
    private static final LocalDate SECOND_DAY = LocalDate.of(2027, 6, 25);

    private final CourseModule mechanics = CourseModule.create(1, "tecnologia meccanica", 6, new ProfessorCode("PROF0002"));
    private final CourseModule materials = CourseModule.create(2, "tecnologia dei materiali", 6, new ProfessorCode("PROF0003"));
    private Course course;

    private final ExaminationRepositoryPort examinations = mock(ExaminationRepositoryPort.class);
    private final ExaminationOutcomeRepositoryPort outcomes = mock(ExaminationOutcomeRepositoryPort.class);
    private final ExaminationAppealRepositoryPort appeals = mock(ExaminationAppealRepositoryPort.class);
    private final CourseRepositoryPort courses = mock(CourseRepositoryPort.class);
    private final StudentRepositoryPort students = mock(StudentRepositoryPort.class);
    private final ModuleResultRepositoryPort moduleResults = mock(ModuleResultRepositoryPort.class);
    private final List<ModuleResult> stored = new ArrayList<>();
    private AcceptGradeHandler handler;
    private Regulation regulation = RegulationFixtures.initial();

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        course = new Course(MiurAcronymType.values()[0], "tecnologia meccanica e dei materiali", CourseType.ING_MECCANICA,
            12, true, 2, new ProfessorCode("PROF0001"), DegreeCourseId.newId());
        course.defineModules(List.of(mechanics, materials));
        when(courses.findById(course.getId())).thenReturn(Optional.of(course));

        UserId account = UserId.newId();
        when(students.findByUsername(USERNAME)).thenReturn(Optional.of(new Student(account, REGISTER, course.getDegreeCourseId(), new StudyPlan("ORD270", Set.of(course.getId())))));
        AccountDirectory accounts = mock(AccountDirectory.class);
        AccountSummary summary = mock(AccountSummary.class);
        when(summary.firstName()).thenReturn("Giorgia");
        when(summary.lastName()).thenReturn("Conti");
        when(accounts.requireById(account)).thenReturn(summary);

        when(moduleResults.findByRegisterAndCourseId(REGISTER, course.getId())).thenAnswer(call -> List.copyOf(stored));
        doAnswer(call -> {
            for (ModuleResult r : (Collection<ModuleResult>) call.getArgument(0)) { stored.remove(r); stored.add(r); }
            return null;
        }).when(moduleResults).saveAll(any());

        DegreeCourseRepositoryPort degreeCourses = mock(DegreeCourseRepositoryPort.class);
        handler = new AcceptGradeHandler(examinations, outcomes, appeals, courses, students,
            new BookletEntryViewAssembler(courses, degreeCourses), mock(DomainEventPublisher.class), accounts,
            moduleResults, year -> Regulation.inForceIn(year, List.of(regulation)), Clock.fixed(Instant.parse("2027-07-01T10:00:00Z"), ZoneOffset.UTC));
    }

    private long outcomeFor(long appealId, CourseModule module, LocalDate day, int grade) {
        ExaminationAppeal appeal = ExaminationAppeal.restore(appealId, course.getId(), module.id(), module.professorCode(),
            null, day, Set.of(REGISTER));
        when(appeals.findById(appealId)).thenReturn(Optional.of(appeal));
        ExaminationOutcome outcome = ExaminationOutcome.restore(appealId * 10, appealId, REGISTER, true, grade, false, true, false, null);
        when(outcomes.findById(appealId * 10)).thenReturn(Optional.of(outcome));
        return appealId * 10;
    }

    @Test
    void theFirstModuleIsAModuleResultAndTheSecondRecordsTheCourse() {
        GradeAcceptanceView first = handler.handle(new AcceptGradeCommand(USERNAME, outcomeFor(1, mechanics, FIRST_DAY, 28)));

        assertThat(first.isRecorded()).isFalse();
        assertThat(first.partial().missingModules()).extracting(m -> m.name()).containsExactly("tecnologia dei materiali");
        assertThat(first.partial().validUntil()).isEqualTo(LocalDate.of(2027, 8, 31));
        verify(examinations, never()).save(any());
        verify(students).requireOpen(REGISTER);

        GradeAcceptanceView second = handler.handle(new AcceptGradeCommand(USERNAME, outcomeFor(2, materials, SECOND_DAY, 25)));

        ArgumentCaptor<Examination> saved = ArgumentCaptor.forClass(Examination.class);
        verify(examinations).save(saved.capture());
        assertThat(saved.getValue().getGrade()).isEqualTo(27);   // (28*6 + 25*6) / 12 = 26.5 -> 27
        assertThat(second.isRecorded()).isTrue();
        assertThat(second.entry().modules()).hasSize(2);
        assertThat(stored).allMatch(r -> r.isRecorded());
    }

    @Test
    void aModuleAlreadyPassedThisYearCannotBeAcceptedAgain() {
        handler.handle(new AcceptGradeCommand(USERNAME, outcomeFor(1, mechanics, FIRST_DAY, 28)));

        assertThatThrownBy(() -> handler.handle(new AcceptGradeCommand(USERNAME, outcomeFor(3, mechanics, SECOND_DAY, 30))))
            .isInstanceOf(StateConflictException.class);
    }

    @Test
    void aModuleOfTheNextAcademicYearDoesNotCompleteALapsedOne() {
        handler.handle(new AcceptGradeCommand(USERNAME, outcomeFor(1, mechanics, LocalDate.of(2026, 6, 20), 28)));

        GradeAcceptanceView next = handler.handle(new AcceptGradeCommand(USERNAME, outcomeFor(2, materials, FIRST_DAY, 25)));

        assertThat(next.isRecorded()).isFalse();
        assertThat(next.partial().missingModules()).extracting(m -> m.name()).containsExactly("tecnologia meccanica");
        verify(examinations, never()).save(any());
    }

    /** As above, under a regulation that lets a module count for two academic years. */
    @Test
    void theRegulationMayLetAModuleCountForTwoYears() {
        regulation = RegulationFixtures.another(2000);
        GradeAcceptanceView first = handler.handle(new AcceptGradeCommand(USERNAME, outcomeFor(1, mechanics, LocalDate.of(2026, 6, 20), 28)));
        assertThat(first.partial().validUntil()).isEqualTo(LocalDate.of(2027, 8, 31));

        assertThat(handler.handle(new AcceptGradeCommand(USERNAME, outcomeFor(2, materials, FIRST_DAY, 25))).isRecorded()).isTrue();
    }
}
