package com.alex.unijourneybackend.modules.credit_recognition.application.service;

import java.time.Clock;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.common.events.application.port.out.DomainEventPublisher;
import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.credit_recognition.application.api.ExamRecognition;
import com.alex.unijourneybackend.modules.credit_recognition.application.port.out.CreditRecognitionRepositoryPort;
import com.alex.unijourneybackend.modules.credit_recognition.application.readmodel.CreditSheet;
import com.alex.unijourneybackend.modules.credit_recognition.application.readmodel.CreditsToEvaluate;
import com.alex.unijourneybackend.modules.credit_recognition.domain.enums.CreditRecognitionStatus;
import com.alex.unijourneybackend.modules.credit_recognition.domain.event.CreditRecognitionEvaluatedEvent;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.CreditRecognition;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.PassedExam;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.Recognition;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.RecognizedCourse;
import com.alex.unijourneybackend.modules.credit_recognition.domain.service.RecognitionRules;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.examination_outcome.application.api.PendingGrades;
import com.alex.unijourneybackend.modules.professor_duty.application.api.ProfessorDuties;
import com.alex.unijourneybackend.modules.professor_duty.domain.model.Duty;
import com.alex.unijourneybackend.modules.student.application.api.ElectivePlaces;
import com.alex.unijourneybackend.modules.student.application.port.out.CourseBookingsPort;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/**
 * The professor's side. The duty for the degree course is asked for at every call: without it, or for one's own credits, a file does not
 * exist. What is recognised enters the booklet at once, in the same transaction.
 */
@Service
@Transactional(readOnly = true)
public class CreditRecognitionDesk {

    private final CreditRecognitionRepositoryPort files;
    private final CreditRecognitionService views;
    private final EarnedCredits credits;
    private final ExamRecognition recognition;
    private final ProfessorDuties duties;
    private final AccountDirectory accounts;
    private final StudentRepositoryPort students;
    private final DegreeCourseRepositoryPort degreeCourses;
    private final CourseRepositoryPort courses;
    private final ElectivePlaces electives;
    private final PendingGrades grades;
    private final CourseBookingsPort bookings;
    private final DomainEventPublisher events;
    private final Clock clock;

    CreditRecognitionDesk(
        CreditRecognitionRepositoryPort files,
        CreditRecognitionService views,
        EarnedCredits credits,
        ExamRecognition recognition,
        ProfessorDuties duties,
        AccountDirectory accounts,
        StudentRepositoryPort students,
        DegreeCourseRepositoryPort degreeCourses,
        CourseRepositoryPort courses,
        ElectivePlaces electives,
        PendingGrades grades,
        CourseBookingsPort bookings,
        DomainEventPublisher events,
        Clock clock
    ) {
        this.files = files;
        this.views = views;
        this.credits = credits;
        this.recognition = recognition;
        this.duties = duties;
        this.accounts = accounts;
        this.students = students;
        this.degreeCourses = degreeCourses;
        this.courses = courses;
        this.electives = electives;
        this.grades = grades;
        this.bookings = bookings;
        this.events = events;
        this.clock = clock;
    }

    public List<CreditsToEvaluate> list(String professor) {
        UserId self = accountOf(professor);
        List<CreditRecognition> found = files.findByDegreeCourses(duties.degreeCoursesOf(professor, Duty.CREDIT_RECOGNITIONS)).stream()
            .filter(file -> !file.getAccount().equals(self))
            .toList();
        Map<UserId, AccountSummary> people = accounts.findAllById(found.stream().map(CreditRecognition::getAccount).collect(Collectors.toSet()));
        return found.stream().map(file -> row(file, people.get(file.getAccount()))).toList();
    }

    public CreditSheet sheet(String professor, UUID id) {
        return sheet(visible(professor, files.findById(id)));
    }

    @Transactional
    public CreditSheet recognize(String professor, UUID id, String note, List<Recognition> decisions) {
        CreditRecognition file = visible(professor, files.findForUpdate(id));
        // a booking or the grade of the same course, at this moment, waits and then finds the course passed
        students.lockForClosing(file.getRegister());
        Student career = openCareer(file)
            .orElseThrow(() -> new StateConflictException("The career of these credits is over: they can only be rejected."));
        EarnedCredits.Plan plan = credits.planOf(career);
        List<RecognizedCourse> recognized = RecognitionRules.apply(
            plan.courses(), credits.examsBefore(file.getAccount(), file.getRegister()), decisions);
        file.recognize(accountOf(professor), note, decisions, clock.instant());

        Set<CourseId> ids = recognized.stream().map(RecognizedCourse::course).collect(Collectors.toSet());
        // refused or accepted, the student decides first: afterwards the new grade would be lost
        if (grades.existFor(file.getRegister(), ids))
            throw new StateConflictException("The student has a new grade to accept or refuse for one of these courses: leave it out, or wait.");
        AccountSummary student = accounts.requireById(file.getAccount());
        electives.place(career, ids.stream().filter(plan.electives()::containsKey).map(plan.electives()::get).toList(), student.username());
        courses.findAllByIds(ids).values().forEach(course -> bookings.cancelOpenBookings(career, student.username(), course));
        recognition.record(recognized, file.getRegister(), student);
        return answered(file);
    }

    @Transactional
    public CreditSheet reject(String professor, UUID id, String reasons) {
        CreditRecognition file = visible(professor, files.findForUpdate(id));
        file.reject(accountOf(professor), reasons, clock.instant());
        return answered(file);
    }

    private CreditSheet answered(CreditRecognition file) {
        files.saveAnswer(file);
        CreditSheet sheet = sheet(file);
        accounts.findById(file.getAccount()).ifPresent(student -> events.publish(List.of(CreditRecognitionEvaluatedEvent.create(
            student.username(), sheet.file().file().degreeCourse(), file.getStatus() == CreditRecognitionStatus.RECOGNIZED,
            file.getEvaluation().orElseThrow().note(), clock.instant()))));
        return sheet;
    }

    private CreditRecognition visible(String professor, Optional<CreditRecognition> found) {
        UserId self = accountOf(professor);
        return found
            .filter(file -> !file.getAccount().equals(self))
            // without the duty not even its existence is told
            .filter(file -> duties.isEntrusted(professor, Duty.CREDIT_RECOGNITIONS, file.getDegreeCourse()))
            .orElseThrow(() -> new NoSuchElementException("Credits to evaluate not found."));
    }

    private CreditSheet sheet(CreditRecognition file) {
        CreditsToEvaluate row = row(file, accounts.findById(file.getAccount()).orElse(null));
        if (!file.isOpen()) return new CreditSheet(row, List.of(), List.of(), false, false);
        Optional<Student> career = openCareer(file);
        if (career.isEmpty()) return new CreditSheet(row, List.of(), List.of(), false, true);

        List<PassedExam> exams = credits.examsBefore(file.getAccount(), file.getRegister());
        EarnedCredits.Plan plan = credits.planOf(career.get());
        Map<CourseId, Set<UUID>> proposed = RecognitionRules.propose(plan.courses(), exams).stream()
            .collect(Collectors.toMap(Recognition::course, Recognition::exams));
        Map<Register, String> origins = students.findCareers(file.getAccount()).stream()
            .collect(Collectors.toMap(Student::getRegister, other -> nameOf(other.getDegreeCourseId())));
        return new CreditSheet(
            row,
            exams.stream()
                .sorted(Comparator.comparing(PassedExam::name))
                .map(exam -> new CreditSheet.Exam(exam.id(), exam.name(), origins.getOrDefault(exam.register(), ""), name(exam.subject()),
                    exam.cfu(), exam.grade(), exam.honors(), exam.date()))
                .toList(),
            plan.courses().stream()
                .map(course -> new CreditSheet.PlannedCourse(course.id().id(), course.name(), name(course.subject()), course.cfu(),
                    course.yearOfStudy(), plan.electives().containsKey(course.id()), proposed.getOrDefault(course.id(), Set.of())))
                .toList(),
            true, true);
    }

    private Optional<Student> openCareer(CreditRecognition file) {
        return students.findById(file.getAccount()).filter(Student::isActive).filter(career -> career.getRegister().equals(file.getRegister()));
    }

    private CreditsToEvaluate row(CreditRecognition file, AccountSummary student) {
        return new CreditsToEvaluate(views.view(file), student == null ? "" : student.firstName(), student == null ? "" : student.lastName());
    }

    private String nameOf(DegreeCourseId id) {
        return degreeCourses.findById(id).map(course -> course.getName()).orElse("");
    }

    private UserId accountOf(String username) {
        return accounts.requireByUsername(username).id();
    }

    private static String name(Enum<?> value) {
        return value == null ? null : value.name();
    }
}
