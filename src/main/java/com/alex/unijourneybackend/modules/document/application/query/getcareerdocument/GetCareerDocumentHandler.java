package com.alex.unijourneybackend.modules.document.application.query.getcareerdocument;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.domain.model.DegreeCourse;
import com.alex.unijourneybackend.modules.document.application.port.out.DocumentRendererPort;
import com.alex.unijourneybackend.modules.document.application.readmodel.CareerDocument;
import com.alex.unijourneybackend.modules.document.application.readmodel.PdfFile;
import com.alex.unijourneybackend.common.domain.time.AcademicYear;
import com.alex.unijourneybackend.modules.document.domain.model.GradeSummary;
import com.alex.unijourneybackend.modules.examination.application.port.out.ExaminationRepositoryPort;
import com.alex.unijourneybackend.modules.examination.application.readmodel.BookletEntryView;
import com.alex.unijourneybackend.modules.examination.application.readmodel.BookletEntryViewAssembler;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

@Service
public class GetCareerDocumentHandler implements QueryHandler<GetCareerDocumentQuery, PdfFile> {

    private final AccountDirectory accounts;
    private final StudentRepositoryPort students;
    private final DegreeCourseRepositoryPort degreeCourses;
    private final CourseRepositoryPort courses;
    private final ExaminationRepositoryPort examinations;
    private final BookletEntryViewAssembler bookletAssembler;
    private final DocumentRendererPort renderer;
    private final Clock clock;

    public GetCareerDocumentHandler(
        AccountDirectory accounts,
        StudentRepositoryPort students,
        DegreeCourseRepositoryPort degreeCourses,
        CourseRepositoryPort courses,
        ExaminationRepositoryPort examinations,
        BookletEntryViewAssembler bookletAssembler,
        DocumentRendererPort renderer,
        Clock clock
    ) {
        this.accounts = accounts;
        this.students = students;
        this.degreeCourses = degreeCourses;
        this.courses = courses;
        this.examinations = examinations;
        this.bookletAssembler = bookletAssembler;
        this.renderer = renderer;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public PdfFile handle(GetCareerDocumentQuery query) {
        AccountSummary account = query.accountId() != null
            ? accounts.requireById(query.accountId())
            : accounts.requireByUsername(query.username());

        Student career = career(account.id(), query.register());
        if (!query.type().isAvailableFor(career.getStatus()))
            throw new StateConflictException("The document '%s' is not issued for a career in state %s."
                .formatted(query.type().slug(), career.getStatus()));

        CareerDocument document = document(query, account, career);
        byte[] pdf = renderer.render(document, query.locale());
        return new PdfFile("%s-%s.pdf".formatted(query.type().slug(), career.getRegister().value()), pdf);
    }

    private Student career(UserId accountId, String register) {
        return students.findCareers(accountId).stream()
            .filter(career -> career.getRegister().value().equals(register))
            .findFirst()
            .orElseThrow(() -> new NoSuchElementException("Career with register '%s' not found.".formatted(register)));
    }

    private CareerDocument document(GetCareerDocumentQuery query, AccountSummary account, Student career) {
        LocalDate today = LocalDate.now(clock);
        List<BookletEntryView> exams = bookletAssembler.assembleAll(examinations.findByRegister(career.getRegister()))
            .stream()
            .sorted(Comparator.comparing((BookletEntryView exam) -> exam.date(), Comparator.nullsLast(Comparator.naturalOrder()))) // NOSONAR java:S1612
            .toList();
        GradeSummary grades = GradeSummary.of(exams.stream()
            .filter(exam -> exam.grade() != null)
            .map(exam -> new GradeSummary.Grade(exam.grade(), exam.courseCfu()))
            .toList());

        return new CareerDocument(
            query.type(),
            UUID.randomUUID().toString(),
            today,
            new CareerDocument.Holder(account.firstName(), account.lastName(), account.taxCode(), account.dob()),
            career(career, today),
            exams,
            grades);
    }

    private CareerDocument.Career career(Student career, LocalDate today) {
        DegreeCourse degreeCourse = degreeCourses.findById(Objects.requireNonNull(career.getDegreeCourseId())).orElse(null);
        AcademicYear current = AcademicYear.of(today);
        int planCfu = career.getStudyPlan().getCourseIds().stream()
            .flatMap(id -> courses.findById(Objects.requireNonNull(id)).stream())
            .mapToInt(course -> Objects.requireNonNullElse(course.getCfu(), 0))
            .sum() + career.getStudyPlan().openCfu();
        return new CareerDocument.Career(
            career.getRegister().value(),
            degreeCourse == null ? null : degreeCourse.getName(),
            degreeCourse == null ? null : degreeCourse.getGraduationClass().name(),
            degreeCourse == null ? 0 : degreeCourse.getDuration(),
            career.getStatus().name(),
            career.getEnrolledOn(),
            current.toString(),
            current.yearOfCourseSince(AcademicYear.of(career.getYearsCountedFrom())),
            career.getGraduation().map(g -> g.date()).orElse(null), // NOSONAR java:S1612
            career.getGraduation().map(g -> g.finalGrade()).orElse(null), // NOSONAR java:S1612
            career.getGraduation().map(g -> g.honors()).orElse(false), // NOSONAR java:S1612
            career.getTransferredOn().orElse(null),
            planCfu);
    }
}
