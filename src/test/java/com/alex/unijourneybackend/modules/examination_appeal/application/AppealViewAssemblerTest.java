package com.alex.unijourneybackend.modules.examination_appeal.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.modules.regulation.RegulationFixtures;
import com.alex.unijourneybackend.modules.student.domain.model.StudyPlan;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.examination_appeal.application.support.ExamAccess;
import com.alex.unijourneybackend.modules.examination_appeal.application.support.MissingPrerequisites;
import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.examination_appeal.application.readmodel.AppealAction;
import com.alex.unijourneybackend.modules.examination_appeal.application.readmodel.AppealView;
import com.alex.unijourneybackend.modules.examination_appeal.application.readmodel.AppealViewAssembler;
import com.alex.unijourneybackend.modules.examination_appeal.domain.model.ExaminationAppeal;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorRepositoryPort;
import com.alex.unijourneybackend.modules.professor.domain.model.Professor;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.student.application.api.ConditionalEnrollments;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** The actions (hence the HATEOAS links) follow the domain rules for each viewer. */
class AppealViewAssemblerTest {

    private static final LocalDate APPEAL_DATE = LocalDate.of(2026, 12, 22);
    private static final CourseId COURSE_ID = new CourseId(UUID.randomUUID());
    private static final Register STUDENT = new Register("100001");

    private static final ProfessorCode PROFESSOR = new ProfessorCode("PROF0001");

    private final CourseRepositoryPort courses = mock(CourseRepositoryPort.class);
    private final ProfessorRepositoryPort professors = mock(ProfessorRepositoryPort.class);
    private final AccountDirectory accounts = mock(AccountDirectory.class);
    private final MissingPrerequisites prerequisites = mock(MissingPrerequisites.class);
    private AppealViewAssembler assembler;

    @BeforeEach
    void setUp() {
        Course course = mock(Course.class);
        when(course.getName()).thenReturn("Analisi 1");
        when(course.getCfu()).thenReturn(9);
        when(course.getId()).thenReturn(COURSE_ID);
        when(course.getYearOfStudy()).thenReturn(1);
        when(course.teachingSemester(any())).thenReturn(2);
        when(course.getDegreeCourseId()).thenReturn(DegreeCourseId.newId());

        when(courses.findAllByIds(anyCollection())).thenReturn(Map.of(COURSE_ID, course));
        DegreeCourseRepositoryPort degreeCourses = mock(DegreeCourseRepositoryPort.class);
        when(degreeCourses.findById(any())).thenReturn(Optional.empty());
        UserId professorAccount = UserId.newId();
        when(professors.findAllByProfessorCodes(anyCollection())).thenReturn(Map.of(PROFESSOR, new Professor(professorAccount, PROFESSOR)));
        StudentRepositoryPort students = mock(StudentRepositoryPort.class);
        when(students.findByRegisters(anyCollection())).thenReturn(List.of());

        // names come from the accounts (user module), not from the profiles
        AccountSummary professor = mock(AccountSummary.class);
        when(professor.firstName()).thenReturn("Ada");
        when(professor.lastName()).thenReturn("Rossi");
        when(accounts.findAllById(anyCollection())).thenReturn(Map.of());
        when(accounts.findAllById(List.of(professorAccount))).thenReturn(Map.of(professorAccount, professor));

        assembler = new AppealViewAssembler(courses, degreeCourses, professors, students, accounts, new ExamAccess(RegulationFixtures.directory(RegulationFixtures.initial())), prerequisites, conditional);
    }

    private final ConditionalEnrollments conditional = mock(ConditionalEnrollments.class);

    private static Student student(LocalDate enrolledOn) {
        return new Student(UserId.newId(), STUDENT, DegreeCourseId.newId(), new StudyPlan("ORD270", Set.of(COURSE_ID)), enrolledOn);
    }

    private static ExaminationAppeal appeal(Register... booked) {
        return ExaminationAppeal.restore(1L, COURSE_ID, PROFESSOR, "Appello", APPEAL_DATE, Set.of(booked));
    }

    /** The capacity test found one query per course and per professor here: it was the first limit of the system. */
    @Test
    void namesOfAnyNumberOfAppealsTakeOneQueryPerKind() {
        List<AppealView> views = assembler.forStudent(List.of(appeal(), appeal(STUDENT), appeal()), student(LocalDate.of(2025, 10, 1)), APPEAL_DATE);

        assertThat(views).hasSize(3).allSatisfy(view -> {
            assertThat(view.course()).isEqualTo("Analisi 1");
            assertThat(view.professorFullName()).isEqualTo("Ada Rossi");
        });
        verify(courses).findAllByIds(Set.of(COURSE_ID));
        verify(professors).findAllByProfessorCodes(Set.of(PROFESSOR));
        verifyNoMoreInteractions(courses, professors);
    }

    @Test
    void studentCanBookOnlyBeforeTheAppealDay() {
        assertThat(assembler.forStudent(appeal(), student(LocalDate.of(2025, 10, 1)), APPEAL_DATE.minusDays(1)).actions())
            .containsExactly(AppealAction.BOOK);
        assertThat(assembler.forStudent(appeal(), student(LocalDate.of(2025, 10, 1)), APPEAL_DATE).actions()).isEmpty();
    }

    @Test
    void bookedStudentCanCancelUntilTheDayBeforeTheAppeal() {
        assertThat(assembler.forStudent(appeal(STUDENT), student(LocalDate.of(2025, 10, 1)), APPEAL_DATE.minusDays(1)).actions())
            .containsExactly(AppealAction.CANCEL_BOOKING);
        // from the appeal day the result may be recorded: accepted or refused, no longer cancelled
        assertThat(assembler.forStudent(appeal(STUDENT), student(LocalDate.of(2025, 10, 1)), APPEAL_DATE).actions()).isEmpty();
        assertThat(assembler.forStudent(appeal(STUDENT), student(LocalDate.of(2025, 10, 1)), APPEAL_DATE.plusDays(1)).actions()).isEmpty();
    }

    @Test
    void anExamBeforeTheEndOfItsLecturesIsShownWithoutTheBooking() {
        Student firstYear = student(LocalDate.of(2026, 10, 1));

        AppealView view = assembler.forStudent(appeal(), firstYear, APPEAL_DATE.minusDays(1));

        assertThat(view.actions()).isEmpty();
        assertThat(view.opensOn()).isEqualTo(LocalDate.of(2027, 6, 12));
        // a booking made before the rule can still be cancelled
        assertThat(assembler.forStudent(appeal(STUDENT), firstYear, APPEAL_DATE.minusDays(1)).actions())
            .containsExactly(AppealAction.CANCEL_BOOKING);
        assertThat(assembler.forStudent(appeal(), student(LocalDate.of(2025, 10, 1)), APPEAL_DATE.minusDays(1)).opensOn()).isNull();
    }

    @Test
    void anExamThatWaitsForOthersNamesThemAndHasNoBooking() {
        Student student = student(LocalDate.of(2025, 10, 1));
        when(prerequisites.of(student, Set.of(COURSE_ID))).thenReturn(Map.of(COURSE_ID, List.of("Geometria")));

        AppealView view = assembler.forStudent(appeal(), student, APPEAL_DATE.minusDays(1));
        AppealView booked = assembler.forStudent(appeal(STUDENT), student, APPEAL_DATE.minusDays(1));

        assertThat(view.missingPrerequisites()).containsExactly("Geometria");
        assertThat(view.actions()).isEmpty();
        // booked before the prerequisite was introduced: it stays
        assertThat(booked.missingPrerequisites()).isEmpty();
        assertThat(booked.actions()).containsExactly(AppealAction.CANCEL_BOOKING);
    }

    @Test
    void professorDeletesOnlyEmptyAppealsAndGradesFromTheAppealDay() {
        assertThat(assembler.forProfessor(appeal(), APPEAL_DATE.minusDays(1)).actions())
            .containsExactly(AppealAction.DELETE);
        assertThat(assembler.forProfessor(appeal(STUDENT), APPEAL_DATE.minusDays(1)).actions()).isEmpty();
        assertThat(assembler.forProfessor(appeal(STUDENT), APPEAL_DATE).actions())
            .containsExactly(AppealAction.RECORD_OUTCOMES);
    }

    @Test
    void professorViewListsBookedStudentsAndPlainViewHasNoActions() {
        AppealView professorView = assembler.forProfessor(appeal(STUDENT), APPEAL_DATE);
        assertThat(professorView.students()).extracting(student -> student.register()).containsExactly("100001"); // NOSONAR java:S1612
        assertThat(professorView.courseCfu()).isEqualTo(9);

        assertThat(assembler.plain(List.of(appeal(STUDENT))).get(0).actions()).isEmpty();
    }
}
