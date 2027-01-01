package com.alex.unijourneybackend.modules.degree_change.application.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.domain.exception.DomainValidationException;
import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.events.application.port.out.DomainEventPublisher;
import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.enums.CourseActivity;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.curriculum.application.api.CurriculumCatalog;
import com.alex.unijourneybackend.modules.curriculum.domain.model.Curriculum;
import com.alex.unijourneybackend.modules.degree_change.application.port.out.DegreeChangeRepositoryPort;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.AttachmentFile;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.EvaluationSheet;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.RequestToEvaluate;
import com.alex.unijourneybackend.modules.degree_change.domain.enums.DegreeChangeStatus;
import com.alex.unijourneybackend.modules.degree_change.domain.event.DegreeChangeEvaluatedEvent;
import com.alex.unijourneybackend.modules.degree_change.domain.model.Attachment;
import com.alex.unijourneybackend.modules.degree_change.domain.model.DegreeChangeRequest;
import com.alex.unijourneybackend.modules.credit_recognition.application.api.ExamRecognition;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.PassedExam;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.PlanCourse;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.Recognition;
import com.alex.unijourneybackend.modules.credit_recognition.domain.service.RecognitionRules;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.domain.enums.DegreeType;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.professor_duty.application.api.ProfessorDuties;
import com.alex.unijourneybackend.modules.professor_duty.domain.model.Duty;
import com.alex.unijourneybackend.modules.regulation.application.api.RegulationDirectory;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/**
 * The professor's side of a change of degree course. The duty for the destination is asked for at every call; drafts, withdrawn
 * requests and the professor's own do not exist here.
 */
@Service
@Transactional(readOnly = true)
public class DegreeChangeDesk {

    private static final Set<DegreeChangeStatus> SHOWN = Set.of(DegreeChangeStatus.SUBMITTED, DegreeChangeStatus.ACCEPTED,
        DegreeChangeStatus.REJECTED, DegreeChangeStatus.CONFIRMED, DegreeChangeStatus.EXPIRED);

    private final DegreeChangeRepositoryPort requests;
    private final DegreeChangeViews views;
    private final ExamRecognition recognition;
    private final ProfessorDuties duties;
    private final AccountDirectory accounts;
    private final StudentRepositoryPort students;
    private final CurriculumCatalog curricula;
    private final CourseRepositoryPort courses;
    private final DegreeCourseRepositoryPort degreeCourses;
    private final RegulationDirectory regulations;
    private final DomainEventPublisher events;
    private final Clock clock;

    public DegreeChangeDesk(
        DegreeChangeRepositoryPort requests,
        DegreeChangeViews views,
        ExamRecognition recognition,
        ProfessorDuties duties,
        AccountDirectory accounts,
        StudentRepositoryPort students,
        CurriculumCatalog curricula,
        CourseRepositoryPort courses,
        DegreeCourseRepositoryPort degreeCourses,
        RegulationDirectory regulations,
        DomainEventPublisher events,
        Clock clock
    ) {
        this.requests = requests;
        this.views = views;
        this.recognition = recognition;
        this.duties = duties;
        this.accounts = accounts;
        this.students = students;
        this.curricula = curricula;
        this.courses = courses;
        this.degreeCourses = degreeCourses;
        this.regulations = regulations;
        this.events = events;
        this.clock = clock;
    }

    public List<RequestToEvaluate> list(String professor) {
        UserId self = accountOf(professor);
        List<DegreeChangeRequest> found = requests.findToEvaluate(duties.degreeCoursesOf(professor, Duty.DEGREE_CHANGES)).stream()
            .filter(request -> !request.getAccount().equals(self))
            .toList();
        Map<UserId, AccountSummary> people = accounts.findAllById(found.stream().map(request -> request.getAccount()).collect(Collectors.toSet()));
        return found.stream().map(request -> row(request, people.get(request.getAccount()))).toList();
    }

    public EvaluationSheet sheet(String professor, UUID id) {
        return sheet(visible(professor, requests.findById(id)));
    }

    @Transactional
    public EvaluationSheet accept(String professor, UUID id, int entryYear, String note, List<Recognition> recognitions) {
        DegreeChangeRequest request = visible(professor, requests.findForUpdate(id));
        if (!isCareerOpen(request)) throw new StateConflictException("The career of the request is over: it can only be rejected.");
        if (isDegreeHeld(request)) throw new StateConflictException("The student already holds this degree: the request can only be rejected.");
        Plan plan = planOf(request)
            .orElseThrow(() -> new StateConflictException("The curriculum of the request is no longer offered: it can only be rejected."));
        RecognitionRules.apply(plan.courses(), recognition.passedExams(request.getRegister()), recognitions);
        if (entryYear < 1 || entryYear > plan.lastYear())
            throw new DomainValidationException("The year must be between 1 and %d.".formatted(plan.lastYear()));

        request.accept(accountOf(professor), entryYear, note, recognitions, clock.instant());
        requests.update(request);
        requests.addRecognitions(id, recognitions);
        return answered(request, true);
    }

    @Transactional
    public EvaluationSheet reject(String professor, UUID id, String reasons) {
        DegreeChangeRequest request = visible(professor, requests.findForUpdate(id));
        request.reject(accountOf(professor), reasons, clock.instant());
        requests.update(request);
        return answered(request, false);
    }

    public AttachmentFile download(String professor, UUID id, UUID attachmentId) {
        Attachment attachment = visible(professor, requests.findById(id)).attachment(attachmentId);
        return new AttachmentFile(attachment.fileName(), attachment.type().mediaType(), requests.contentOf(attachmentId));
    }

    private EvaluationSheet answered(DegreeChangeRequest request, boolean accepted) {
        EvaluationSheet sheet = sheet(request);
        accounts.findById(request.getAccount()).ifPresent(student -> events.publish(List.of(DegreeChangeEvaluatedEvent.create(
            student.username(), sheet.request().request().destination(), accepted,
            request.getEvaluation().orElseThrow().note(), clock.instant()))));
        return sheet;
    }

    private DegreeChangeRequest visible(String professor, Optional<DegreeChangeRequest> found) {
        UserId self = accountOf(professor);
        DegreeChangeRequest request = found
            .filter(candidate -> SHOWN.contains(candidate.getStatus()) && !candidate.getAccount().equals(self))
            // without the duty not even its existence is told
            .filter(candidate -> duties.isEntrusted(professor, Duty.DEGREE_CHANGES, candidate.getForm().destination()))
            .orElseThrow(() -> new NoSuchElementException("Request not found."));
        return request;
    }

    private EvaluationSheet sheet(DegreeChangeRequest request) {
        RequestToEvaluate row = row(request, accounts.findById(request.getAccount()).orElse(null));
        if (!request.awaitsEvaluation()) return new EvaluationSheet(row, List.of(), List.of(), 1, Map.of(), false, false);

        List<PassedExam> exams = recognition.passedExams(request.getRegister());
        Optional<Plan> plan = planOf(request);
        List<PlanCourse> planned = plan.map(Plan::courses).orElse(List.of());
        Map<CourseId, Set<UUID>> proposed = RecognitionRules.propose(planned, exams).stream()
            .collect(Collectors.toMap(Recognition::course, Recognition::exams));
        return new EvaluationSheet(
            row,
            exams.stream()
                .sorted(PassedExam.byName())
                .map(exam -> new EvaluationSheet.Exam(
                    exam.id(), exam.label(), name(exam.subject()), exam.cfu(), exam.grade(), exam.honors(), exam.date()))
                .toList(),
            planned.stream()
                .map(course -> new EvaluationSheet.Course(course.id().id(), course.name(), name(course.subject()), course.cfu(),
                    course.yearOfStudy(), proposed.getOrDefault(course.id(), Set.of())))
                .toList(),
            plan.map(Plan::lastYear).orElse(1),
            regulations.inForceOn(LocalDate.now(clock)).entryCfu(levelOf(request.getForm().destination())),
            plan.isPresent() && isCareerOpen(request) && !isDegreeHeld(request),
            true);
    }

    /** What the student would have to pass there. The electives are not in it: the student chooses them after the change. */
    private record Plan(List<PlanCourse> courses, int lastYear) {}

    /** Empty when the curriculum of the request is gone. */
    private Optional<Plan> planOf(DegreeChangeRequest request) {
        DegreeCourseId destination = request.getForm().destination();
        Optional<Curriculum> curriculum;
        try {
            curriculum = curricula.choose(destination, request.getForm().curriculum());
        } catch (NoSuchElementException gone) {
            return Optional.empty();
        }
        // the degree course got its curricula after the request: which one is for the student to say
        if (curriculum.isPresent() && request.getForm().curriculum() == null) return Optional.empty();

        Map<CourseId, Integer> years = curriculum.map(Curriculum::courses).orElse(List.of()).stream()
            .filter(course -> course.yearOfStudy() != null)
            .collect(Collectors.toMap(course -> course.courseId(), course -> course.yearOfStudy()));
        List<Course> all = curriculum
            .map(chosen -> List.copyOf(courses.findAllByIds(chosen.courses().stream().map(course -> course.courseId()).collect(Collectors.toSet())).values()))
            .orElseGet(() -> courses.findByDegreeCourseId(PageQuery.unpaged(), destination).content());
        Set<Integer> allYears = new HashSet<>(Set.of(1));
        curriculum.ifPresent(chosen -> chosen.slots().forEach(slot -> allYears.add(slot.yearOfStudy())));
        all.forEach(course -> allYears.add(years.getOrDefault(course.getId(), course.getYearOfStudy())));
        return Optional.of(new Plan(
            all.stream()
                .filter(course -> course.getActivity() == CourseActivity.TAUGHT)
                .map(course -> new PlanCourse(course.getId(), course.getName(), course.getType(), course.getCfu(),
                    years.getOrDefault(course.getId(), course.getYearOfStudy())))
                .sorted(Comparator.comparing(PlanCourse::yearOfStudy).thenComparing(PlanCourse::name))
                .toList(),
            allYears.stream().max(Comparator.naturalOrder()).orElse(1)));
    }

    private boolean isCareerOpen(DegreeChangeRequest request) {
        return students.findById(request.getAccount())
            .filter(Student::isActive)
            .filter(career -> career.getRegister().equals(request.getRegister()))
            .isPresent();
    }

    private boolean isDegreeHeld(DegreeChangeRequest request) {
        return students.findCareers(request.getAccount()).stream()
            .anyMatch(career -> career.hasGraduatedFrom(request.getForm().destination()));
    }

    private RequestToEvaluate row(DegreeChangeRequest request, AccountSummary student) {
        return new RequestToEvaluate(views.of(request), student == null ? "" : student.firstName(), student == null ? "" : student.lastName());
    }

    private DegreeType levelOf(DegreeCourseId id) {
        return degreeCourses.findById(id).orElseThrow(() -> new NoSuchElementException("Degree course not found.")).getGraduationClass();
    }

    private UserId accountOf(String username) {
        return accounts.requireByUsername(username).id();
    }

    private static String name(Enum<?> value) {
        return value == null ? null : value.name();
    }
}
