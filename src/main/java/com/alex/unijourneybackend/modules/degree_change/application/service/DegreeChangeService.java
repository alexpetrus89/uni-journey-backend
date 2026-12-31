package com.alex.unijourneybackend.modules.degree_change.application.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.domain.exception.DomainValidationException;
import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.events.application.port.out.DomainEventPublisher;
import com.alex.unijourneybackend.modules.curriculum.application.api.CurriculumCatalog;
import com.alex.unijourneybackend.modules.curriculum.domain.model.Curriculum;
import com.alex.unijourneybackend.modules.degree_change.application.api.DegreeChangeHistory;
import com.alex.unijourneybackend.modules.degree_change.application.port.out.DegreeChangeRepositoryPort;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.AttachmentFile;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.DegreeChangeView;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.DestinationView;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.MyDegreeChanges;
import com.alex.unijourneybackend.modules.degree_change.domain.event.DegreeChangeSubmittedEvent;
import com.alex.unijourneybackend.modules.degree_change.domain.model.Attachment;
import com.alex.unijourneybackend.modules.degree_change.domain.model.DegreeChangeRequest;
import com.alex.unijourneybackend.modules.degree_change.domain.model.DegreeChangeRequest.Form;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.domain.enums.DegreeType;
import com.alex.unijourneybackend.modules.degree_course.domain.model.DegreeCourse;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.professor_duty.application.api.ProfessorDuties;
import com.alex.unijourneybackend.modules.professor_duty.domain.model.Duty;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/**
 * The student's side of a change of degree course. Every method starts from the signed-in account: a request of somebody
 * else is not found, whatever its id.
 */
@Service
@Transactional(readOnly = true)
public class DegreeChangeService implements DegreeChangeHistory {

    private final DegreeChangeRepositoryPort requests;
    private final StudentRepositoryPort students;
    private final DegreeCourseRepositoryPort degreeCourses;
    private final CurriculumCatalog curricula;
    private final ProfessorDuties duties;
    private final AccountDirectory accounts;
    private final DegreeChangeViews views;
    private final DomainEventPublisher events;
    private final Clock clock;

    public DegreeChangeService(
        DegreeChangeRepositoryPort requests,
        StudentRepositoryPort students,
        DegreeCourseRepositoryPort degreeCourses,
        CurriculumCatalog curricula,
        ProfessorDuties duties,
        AccountDirectory accounts,
        DegreeChangeViews views,
        DomainEventPublisher events,
        Clock clock
    ) {
        this.requests = requests;
        this.students = students;
        this.degreeCourses = degreeCourses;
        this.curricula = curricula;
        this.duties = duties;
        this.accounts = accounts;
        this.views = views;
        this.events = events;
        this.clock = clock;
    }

    public MyDegreeChanges mine(String username) {
        UserId account = accountOf(username);
        List<DegreeChangeRequest> mine = requests.findByAccount(account);
        boolean mayAsk = mine.stream().noneMatch(request -> request.getStatus().isOpen())
            && students.findById(account).filter(Student::isActive).isPresent();
        return new MyDegreeChanges(views.of(mine), mayAsk);
    }

    /** Where the student may ask to go: the same level, a degree they are not taking nor hold already, and somebody there who evaluates. */
    public List<DestinationView> destinations(String username) {
        Student career = activeCareer(accountOf(username));
        DegreeType level = degreeCourse(career.getDegreeCourseId()).getGraduationClass();
        List<Student> careers = students.findCareers(career.getId());
        return degreeCourses.findAll(PageQuery.unpaged()).content().stream()
            .filter(candidate -> isDestination(career, careers, level, candidate))
            .sorted(Comparator.comparing(candidate -> candidate.getName()))
            .map(candidate -> new DestinationView(candidate.getId().id(), candidate.getName()))
            .toList();
    }

    @Transactional
    public DegreeChangeView draft(String username, Form form) {
        UserId account = accountOf(username);
        Student career = activeCareer(account);
        checkDestination(career, form);
        DegreeChangeRequest request = DegreeChangeRequest.draft(
            account, career.getRegister(), career.getDegreeCourseId(), form, clock.instant());
        requests.create(request);
        return views.of(request);
    }

    @Transactional
    public DegreeChangeView edit(String username, UUID id, Form form) {
        return change(username, id, request -> {
            checkDestination(careerToLeave(request), form);
            request.edit(form, clock.instant());
        });
    }

    /** Checks the destination again: since the draft, its professor or the curriculum may have gone. */
    @Transactional
    public DegreeChangeView submit(String username, UUID id) {
        return change(username, id, request -> {
            checkDestination(careerToLeave(request), request.getForm());
            request.submit(clock.instant());
            DegreeCourseId destination = request.getForm().destination();
            events.publish(List.of(DegreeChangeSubmittedEvent.create(
                request.getAccount().id(), destination.id(), degreeCourse(destination).getName(), clock.instant())));
        });
    }

    @Transactional
    public DegreeChangeView withdraw(String username, UUID id) {
        return change(username, id, request -> request.withdraw(clock.instant()));
    }

    @Transactional
    public void delete(String username, UUID id) {
        own(username, id).requireDeletable();
        requests.delete(id);
    }

    @Transactional
    public DegreeChangeView attach(String username, UUID id, String fileName, byte[] content) {
        return change(username, id, request -> {
            Instant now = clock.instant();
            Attachment attachment = Attachment.received(fileName, content, now);
            request.attach(attachment, now);
            requests.addAttachment(id, attachment, content);
        });
    }

    @Transactional
    public DegreeChangeView detach(String username, UUID id, UUID attachment) {
        return change(username, id, request -> {
            request.detach(attachment, clock.instant());
            requests.removeAttachment(attachment);
        });
    }

    public AttachmentFile download(String username, UUID id, UUID attachmentId) {
        Attachment attachment = requests.findByAccount(accountOf(username)).stream()
            .filter(request -> request.getId().equals(id))
            .findFirst()
            .orElseThrow(DegreeChangeService::notFound)
            .attachment(attachmentId);
        return new AttachmentFile(attachment.fileName(), attachment.type().mediaType(), requests.contentOf(attachmentId));
    }

    @Override
    public List<Entry> ofAccount(UserId account) {
        return views.of(requests.findByAccount(account)).stream()
            .map(view -> new Entry(view.register(), view.destination(), view.status().name(), view.motivation(), view.notes(),
                view.submittedAt(), view.attachments().stream().map(file -> file.fileName()).toList(),
                view.evaluation() == null ? null : view.evaluation().note(),
                view.evaluation() == null ? List.of() : view.evaluation().recognized().stream().map(found -> found.course()).toList()))
            .toList();
    }

    private DegreeChangeView change(String username, UUID id, Consumer<DegreeChangeRequest> action) {
        DegreeChangeRequest request = own(username, id);
        action.accept(request);
        requests.update(request);
        return views.of(request);
    }

    private DegreeChangeRequest own(String username, UUID id) {
        UserId account = accountOf(username);
        return requests.findForUpdate(id).filter(request -> request.getAccount().equals(account)).orElseThrow(DegreeChangeService::notFound);
    }

    private void checkDestination(Student career, Form form) {
        DegreeCourse destination = degreeCourse(form.destination());
        if (!isDestination(career, students.findCareers(career.getId()), degreeCourse(career.getDegreeCourseId()).getGraduationClass(), destination))
            throw new StateConflictException("It is not possible to ask for this degree course.");
        Optional<Curriculum> curriculum = curricula.choose(destination.getId(), form.curriculum());
        if (curriculum.isPresent() && form.curriculum() == null)
            throw new DomainValidationException("This degree course has curricula: choose one.");
    }

    private boolean isDestination(Student career, List<Student> careers, DegreeType level, DegreeCourse candidate) {
        return candidate.getGraduationClass() == level
            && !candidate.getId().equals(career.getDegreeCourseId())
            && careers.stream().noneMatch(past -> past.hasGraduatedFrom(candidate.getId()))
            // nobody evaluates their own request
            && duties.professorsOf(Duty.DEGREE_CHANGES, candidate.getId()).stream().anyMatch(professor -> !professor.equals(career.getId()));
    }

    private Student activeCareer(UserId account) {
        return students.findById(account).filter(Student::isActive)
            .orElseThrow(() -> new StateConflictException("Only a student with an active career can change degree course."));
    }

    /** The career the request was written for: the student may have graduated since. */
    private Student careerToLeave(DegreeChangeRequest request) {
        Student career = activeCareer(request.getAccount());
        if (!career.getRegister().equals(request.getRegister()))
            throw new StateConflictException("The request is about a career that is over.");
        return career;
    }

    private UserId accountOf(String username) {
        return accounts.requireByUsername(username).id();
    }

    private DegreeCourse degreeCourse(DegreeCourseId id) {
        return degreeCourses.findById(id).orElseThrow(() -> new NoSuchElementException("Degree course not found."));
    }

    private static NoSuchElementException notFound() {
        return new NoSuchElementException("Request not found.");
    }
}
