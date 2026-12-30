package com.alex.unijourneybackend.modules.document.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.domain.enums.DegreeType;
import com.alex.unijourneybackend.modules.degree_course.domain.model.DegreeCourse;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.document.application.port.out.DocumentRendererPort;
import com.alex.unijourneybackend.modules.document.application.query.getcareerdocument.GetCareerDocumentHandler;
import com.alex.unijourneybackend.modules.document.application.query.getcareerdocument.GetCareerDocumentQuery;
import com.alex.unijourneybackend.modules.document.application.readmodel.CareerDocument;
import com.alex.unijourneybackend.modules.document.application.readmodel.PdfFile;
import com.alex.unijourneybackend.modules.document.domain.enums.DocumentType;
import com.alex.unijourneybackend.modules.examination.application.port.out.ExaminationRepositoryPort;
import com.alex.unijourneybackend.modules.examination.application.readmodel.BookletEntryView;
import com.alex.unijourneybackend.modules.examination.application.readmodel.BookletEntryViewAssembler;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.enums.CareerStatus;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.model.StudyPlan;
import com.alex.unijourneybackend.modules.student.domain.valueobject.CareerId;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Graduation;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

class GetCareerDocumentHandlerTest {

    private static final UserId ACCOUNT = UserId.newId();
    private static final String USERNAME = "student@unijourney.test";
    private static final DegreeCourseId BACHELOR = DegreeCourseId.newId();
    private static final DegreeCourseId MASTER = DegreeCourseId.newId();

    private final AccountDirectory accounts = mock(AccountDirectory.class);
    private final StudentRepositoryPort students = mock(StudentRepositoryPort.class);
    private final DegreeCourseRepositoryPort degreeCourses = mock(DegreeCourseRepositoryPort.class);
    private final CourseRepositoryPort courses = mock(CourseRepositoryPort.class);
    private final ExaminationRepositoryPort examinations = mock(ExaminationRepositoryPort.class);
    private final BookletEntryViewAssembler booklet = mock(BookletEntryViewAssembler.class);
    private final DocumentRendererPort renderer = mock(DocumentRendererPort.class);
    private final Clock clock = Clock.fixed(LocalDate.of(2026, 12, 10).atStartOfDay(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault());

    private final GetCareerDocumentHandler handler = new GetCareerDocumentHandler(
        accounts, students, degreeCourses, courses, examinations, booklet, renderer, clock);

    private final Student bachelor = Student.restore(CareerId.newId(), ACCOUNT, new Register("100011"), BACHELOR,
        new StudyPlan("ORD270", Set.of()), LocalDate.of(2021, 10, 1), 1, CareerStatus.GRADUATED,
        new Graduation(LocalDate.of(2024, 7, 15), 110, true), null);
    private final Student master = new Student(ACCOUNT, new Register("100012"), MASTER,
        new StudyPlan("ORD270", Set.of()), LocalDate.of(2024, 10, 1));

    GetCareerDocumentHandlerTest() {
        AccountSummary summary = new AccountSummary(ACCOUNT, USERNAME, "Giulia", "Rinaldi", LocalDate.of(1999, 3, 2), 27,
            "RNLGLI99C42H501X", null, "Via Roma 1", "Roma", "Italia", "00100", Set.of(RoleType.STUDENT));
        when(accounts.requireByUsername(USERNAME)).thenReturn(summary);
        when(accounts.requireById(ACCOUNT)).thenReturn(summary);
        when(students.findCareers(ACCOUNT)).thenReturn(List.of(master, bachelor));
        when(degreeCourses.findById(BACHELOR)).thenReturn(Optional.of(DegreeCourse.restore(BACHELOR, "Informatica", DegreeType.BACHELOR, 3)));
        when(degreeCourses.findById(MASTER)).thenReturn(Optional.of(DegreeCourse.restore(MASTER, "Informatica", DegreeType.MASTER, 2)));
        when(examinations.findByRegister(any())).thenReturn(List.of());
        when(renderer.render(any(), any())).thenReturn(new byte[] { 1, 2, 3 });
    }

    @Test
    void rendersADocumentOfAClosedCareerWithItsExamsOldestFirst() {
        when(booklet.assembleAll(anyList())).thenReturn(List.of(
            new BookletEntryView("Reti", 6, 27, false, LocalDate.of(2023, 6, 1), "Informatica"),
            new BookletEntryView("Analisi", 12, 30, true, LocalDate.of(2022, 1, 20), "Informatica")));

        PdfFile pdf = handler.handle(GetCareerDocumentQuery.mine(USERNAME, "100011", DocumentType.DEGREE_CERTIFICATE, Locale.ITALIAN));

        assertThat(pdf.fileName()).isEqualTo("degree-certificate-100011.pdf");
        assertThat(pdf.content()).containsExactly(1, 2, 3);
        ArgumentCaptor<CareerDocument> document = ArgumentCaptor.forClass(CareerDocument.class);
        verify(renderer).render(document.capture(), any());
        assertThat(document.getValue().exams()).extracting(exam -> exam.courseName()).containsExactly("Analisi", "Reti");
        assertThat(document.getValue().grades().earnedCfu()).isEqualTo(18);
        assertThat(document.getValue().career().finalGrade()).isEqualTo(110);
        assertThat(document.getValue().career().honors()).isTrue();
        assertThat(document.getValue().career().degreeType()).isEqualTo("BACHELOR");
        assertThat(document.getValue().issuedOn()).isEqualTo(LocalDate.of(2026, 12, 10));
    }

    @Test
    void computesTheYearOfCourseOfTheOpenCareer() {
        when(booklet.assembleAll(anyList())).thenReturn(List.of());

        handler.handle(GetCareerDocumentQuery.of(ACCOUNT, "100012", DocumentType.ENROLLMENT_CERTIFICATE, Locale.ENGLISH));

        ArgumentCaptor<CareerDocument> document = ArgumentCaptor.forClass(CareerDocument.class);
        verify(renderer).render(document.capture(), any());
        assertThat(document.getValue().career().academicYear()).isEqualTo("2026/2027");
        assertThat(document.getValue().career().yearOfCourse()).isEqualTo(3);
        assertThat(document.getValue().career().beyondDuration()).isTrue();
    }

    @Test
    void refusesADocumentNotIssuedForTheStateOfTheCareer() {
        assertThatThrownBy(() -> handler.handle(GetCareerDocumentQuery.mine(USERNAME, "100012", DocumentType.DEGREE_CERTIFICATE, Locale.ITALIAN)))
            .isInstanceOf(StateConflictException.class);
        assertThatThrownBy(() -> handler.handle(GetCareerDocumentQuery.mine(USERNAME, "100011", DocumentType.ENROLLMENT_CERTIFICATE, Locale.ITALIAN)))
            .isInstanceOf(StateConflictException.class);
        verify(renderer, never()).render(any(), any());
    }

    @Test
    void refusesARegisterThatIsNotACareerOfTheAccount() {
        assertThatThrownBy(() -> handler.handle(GetCareerDocumentQuery.mine(USERNAME, "999999", DocumentType.BOOKLET, Locale.ITALIAN)))
            .isInstanceOf(NoSuchElementException.class);
        verify(renderer, never()).render(any(), any());
    }
}
