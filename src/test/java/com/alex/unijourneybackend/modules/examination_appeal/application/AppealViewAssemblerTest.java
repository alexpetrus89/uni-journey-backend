package com.alex.unijourneybackend.modules.examination_appeal.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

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
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;

/** The actions (hence the HATEOAS links) follow the domain rules for each viewer. */
class AppealViewAssemblerTest {

    private static final LocalDate APPEAL_DATE = LocalDate.of(2026, 12, 22);
    private static final CourseId COURSE_ID = new CourseId(UUID.randomUUID());
    private static final Register STUDENT = new Register("100001");

    private AppealViewAssembler assembler;

    @BeforeEach
    void setUp() {
        Course course = mock(Course.class);
        when(course.getName()).thenReturn("Analisi 1");
        when(course.getCfu()).thenReturn(9);
        when(course.getDegreeCourseId()).thenReturn(DegreeCourseId.newId());

        CourseRepositoryPort courses = mock(CourseRepositoryPort.class);
        when(courses.findById(any())).thenReturn(Optional.of(course));
        DegreeCourseRepositoryPort degreeCourses = mock(DegreeCourseRepositoryPort.class);
        when(degreeCourses.findById(any())).thenReturn(Optional.empty());
        ProfessorRepositoryPort professors = mock(ProfessorRepositoryPort.class);
        when(professors.findByProfessorCode(any())).thenReturn(Optional.empty());
        StudentRepositoryPort students = mock(StudentRepositoryPort.class);
        when(students.findByRegisters(anyCollection())).thenReturn(List.of());

        // names come from the accounts (user module), not from the profiles
        AccountDirectory accounts = mock(AccountDirectory.class);
        when(accounts.findAllById(anyCollection())).thenReturn(Map.of());

        assembler = new AppealViewAssembler(courses, degreeCourses, professors, students, accounts);
    }

    private static ExaminationAppeal appeal(Register... booked) {
        return ExaminationAppeal.restore(1L, COURSE_ID, new ProfessorCode("PROF0001"), "Appello", APPEAL_DATE, Set.of(booked));
    }

    @Test
    void studentCanBookOnlyBeforeTheAppealDay() {
        assertThat(assembler.forStudent(appeal(), STUDENT, APPEAL_DATE.minusDays(1)).actions())
            .containsExactly(AppealAction.BOOK);
        assertThat(assembler.forStudent(appeal(), STUDENT, APPEAL_DATE).actions()).isEmpty();
    }

    @Test
    void bookedStudentCanCancelUntilTheDayBeforeTheAppeal() {
        assertThat(assembler.forStudent(appeal(STUDENT), STUDENT, APPEAL_DATE.minusDays(1)).actions())
            .containsExactly(AppealAction.CANCEL_BOOKING);
        // from the appeal day the result may be recorded: accepted or refused, no longer cancelled
        assertThat(assembler.forStudent(appeal(STUDENT), STUDENT, APPEAL_DATE).actions()).isEmpty();
        assertThat(assembler.forStudent(appeal(STUDENT), STUDENT, APPEAL_DATE.plusDays(1)).actions()).isEmpty();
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
