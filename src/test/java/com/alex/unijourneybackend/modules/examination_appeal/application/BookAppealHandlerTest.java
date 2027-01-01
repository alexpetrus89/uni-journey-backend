package com.alex.unijourneybackend.modules.examination_appeal.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.common.events.application.port.out.DomainEventPublisher;
import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.enums.CourseType;
import com.alex.unijourneybackend.modules.course.domain.enums.MiurAcronymType;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.model.CourseModule;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseModuleId;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.examination.application.port.out.ExaminationRepositoryPort;
import com.alex.unijourneybackend.modules.examination.application.port.out.ModuleResultRepositoryPort;
import com.alex.unijourneybackend.modules.examination_appeal.application.command.book.BookAppealCommand;
import com.alex.unijourneybackend.modules.examination_appeal.application.command.book.BookAppealHandler;
import com.alex.unijourneybackend.modules.examination_appeal.application.port.out.ExaminationAppealRepositoryPort;
import com.alex.unijourneybackend.modules.examination_appeal.application.readmodel.AppealView;
import com.alex.unijourneybackend.modules.examination_appeal.application.readmodel.AppealViewAssembler;
import com.alex.unijourneybackend.modules.examination_appeal.application.support.ExamAccess;
import com.alex.unijourneybackend.modules.examination_appeal.application.support.MissingPrerequisites;
import com.alex.unijourneybackend.modules.examination_appeal.domain.exception.ExamNotOpenException;
import com.alex.unijourneybackend.modules.examination_appeal.domain.exception.PrerequisitesMissingException;
import com.alex.unijourneybackend.modules.examination_appeal.domain.model.ExaminationAppeal;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorRepositoryPort;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.regulation.RegulationFixtures;
import com.alex.unijourneybackend.modules.student.application.api.ConditionalEnrollments;
import com.alex.unijourneybackend.modules.student.domain.exception.ExternalDegreeNotVerifiedException;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.model.StudyPlan;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.student.domain.valueobject.StudyPlanId;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** Booking: an exam opens after the lectures of its semester, whatever link the client kept. */
class BookAppealHandlerTest {

    private static final String USERNAME = "student@unijourney.test";
    private static final Register REGISTER = new Register("100001");
    private static final ProfessorCode PROFESSOR = new ProfessorCode("PROF0001");
    /** Enrolled in October 2026: the first semester ends on 8 January 2027, the second on 11 June. */
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 30);

    private final ExaminationAppealRepositoryPort appeals = mock(ExaminationAppealRepositoryPort.class);
    private final ConditionalEnrollments conditional = mock(ConditionalEnrollments.class);
    private final StudentRepositoryPort students = mock(StudentRepositoryPort.class);
    private final CourseRepositoryPort courses = mock(CourseRepositoryPort.class);
    private final AppealViewAssembler assembler = mock(AppealViewAssembler.class);
    private final MissingPrerequisites prerequisites = mock(MissingPrerequisites.class);
    private BookAppealHandler handler;

    @BeforeEach
    void setUp() {
        ModuleResultRepositoryPort moduleResults = mock(ModuleResultRepositoryPort.class);
        when(moduleResults.findByRegisterAndCourseId(any(), any())).thenReturn(List.of());
        ProfessorRepositoryPort professors = mock(ProfessorRepositoryPort.class);
        when(professors.findById(any())).thenReturn(Optional.empty());
        when(appeals.save(any())).thenAnswer(call -> call.getArgument(0));
        AppealView view = mock(AppealView.class);
        when(view.course()).thenReturn("analisi matematica");
        when(assembler.forStudent(any(ExaminationAppeal.class), any(), any())).thenReturn(view);
        handler = new BookAppealHandler(appeals, mock(ExaminationRepositoryPort.class), students, assembler,
            Clock.fixed(TODAY.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC), mock(DomainEventPublisher.class),
            professors, moduleResults, courses, new ExamAccess(RegulationFixtures.directory(RegulationFixtures.initial())), prerequisites, conditional);
    }

    @Test
    void aConditionalEnrollmentBooksNothing() {
        Course course = course(1, 1);
        ExaminationAppeal appeal = appeal(course, null, LocalDate.of(2027, 1, 20));
        enrolled(course, Map.of());
        doThrow(new ExternalDegreeNotVerifiedException()).when(conditional).requireVerified(any());

        assertThatThrownBy(() -> handler.handle(new BookAppealCommand(USERNAME, 1L))).isInstanceOf(ExternalDegreeNotVerifiedException.class);
        assertThat(appeal.hasBookings()).isFalse();
    }

    @Test
    void theDateOfTheAppealCountsNotTheDayOfTheBooking() {
        Course course = course(1, 1);
        ExaminationAppeal appeal = appeal(course, null, LocalDate.of(2027, 1, 20));
        enrolled(course, Map.of());

        handler.handle(new BookAppealCommand(USERNAME, 1L));

        assertThat(appeal.isBookedBy(REGISTER)).isTrue();
    }

    @Test
    void anAppealBeforeTheEndOfTheLecturesIsRefused() {
        assertRefused(course(1, 1), LocalDate.of(2027, 1, 8), "2027-01-09");
        assertRefused(course(1, 2), LocalDate.of(2027, 1, 20), "2027-06-12");
        assertRefused(course(1, null), LocalDate.of(2027, 1, 20), "2027-06-12");
    }

    @Test
    void anExamOfTheNextYearIsRefused() {
        assertRefused(course(2, 1), LocalDate.of(2027, 6, 20), "2028-01-09");
    }

    /** A course that took another's slot opens with the year of that slot. */
    @Test
    void aSwappedCourseHasTheYearOfItsSlot() {
        Course course = course(1, 1);
        ExaminationAppeal appeal = appeal(course, null, LocalDate.of(2027, 1, 20));
        enrolled(course, Map.of(course.getId(), 3));

        assertThatThrownBy(() -> handler.handle(new BookAppealCommand(USERNAME, 1L))).isInstanceOf(ExamNotOpenException.class);
        assertThat(appeal.hasBookings()).isFalse();
    }

    @Test
    void eachModuleOpensWithItsOwnSemester() {
        CourseModule first = new CourseModule(CourseModuleId.newId(), 1, "modulo A", 6, PROFESSOR, 1);
        CourseModule second = new CourseModule(CourseModuleId.newId(), 2, "modulo B", 6, PROFESSOR, null);
        Course course = course(1, 2);
        course.defineModules(List.of(first, second));
        enrolled(course, Map.of());

        ExaminationAppeal ofFirst = appeal(course, first.id(), LocalDate.of(2027, 1, 20));
        handler.handle(new BookAppealCommand(USERNAME, 1L));
        assertThat(ofFirst.isBookedBy(REGISTER)).isTrue();

        appeal(course, second.id(), LocalDate.of(2027, 1, 20));
        assertThatThrownBy(() -> handler.handle(new BookAppealCommand(USERNAME, 1L))).isInstanceOf(ExamNotOpenException.class);
    }

    @Test
    void anExamWhosePrerequisitesAreNotPassedIsRefusedAndSaysWhich() {
        Course course = course(1, 1);
        ExaminationAppeal appeal = appeal(course, null, LocalDate.of(2027, 1, 20));
        enrolled(course, Map.of());
        when(prerequisites.of(any(), any())).thenReturn(Map.of(course.getId(), List.of("chimica", "geometria")));

        assertThatThrownBy(() -> handler.handle(new BookAppealCommand(USERNAME, 1L)))
            .isInstanceOf(PrerequisitesMissingException.class).hasMessageContaining("chimica, geometria");
        assertThat(appeal.hasBookings()).isFalse();
    }

    private void assertRefused(Course course, LocalDate date, String opensOn) {
        ExaminationAppeal appeal = appeal(course, null, date);
        enrolled(course, Map.of());

        assertThatThrownBy(() -> handler.handle(new BookAppealCommand(USERNAME, 1L)))
            .isInstanceOf(ExamNotOpenException.class).hasMessageContaining(opensOn);
        verify(appeals, never()).save(appeal);
    }

    private static Course course(int year, Integer semester) {
        Course course = new Course(MiurAcronymType.values()[0], "analisi matematica", CourseType.MATEMATICA, 12, true, year, PROFESSOR, DegreeCourseId.newId());
        course.changeSemester(semester);
        return course;
    }

    private ExaminationAppeal appeal(Course course, CourseModuleId module, LocalDate date) {
        ExaminationAppeal appeal = module == null
            ? ExaminationAppeal.of(course, "Appello", date)
            : ExaminationAppeal.ofModule(course, module, "Appello", date);
        when(appeals.findById(1L)).thenReturn(Optional.of(appeal));
        when(courses.findById(course.getId())).thenReturn(Optional.of(course));
        return appeal;
    }

    private void enrolled(Course course, Map<CourseId, Integer> placements) {
        StudyPlan plan = StudyPlan.restore(StudyPlanId.newId(), "ORD270",
            Set.of(course.getId()), placements);
        when(students.findByUsername(USERNAME)).thenReturn(Optional.of(
            new Student(UserId.newId(), REGISTER, course.getDegreeCourseId(), plan, LocalDate.of(2026, 10, 1))));
    }
}
