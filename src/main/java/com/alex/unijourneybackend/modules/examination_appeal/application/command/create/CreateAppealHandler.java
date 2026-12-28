package com.alex.unijourneybackend.modules.examination_appeal.application.command.create;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.domain.exception.ResourceOwnershipException;
import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.common.events.application.port.out.DomainEventPublisher;
import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseModuleId;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.examination_appeal.application.port.out.ExaminationAppealRepositoryPort;
import com.alex.unijourneybackend.modules.examination_appeal.application.readmodel.AppealView;
import com.alex.unijourneybackend.modules.examination_appeal.application.readmodel.AppealViewAssembler;
import com.alex.unijourneybackend.modules.examination_appeal.application.support.ProfessorAppealAccess;
import com.alex.unijourneybackend.modules.examination_appeal.domain.event.ExamAppealScheduledEvent;
import com.alex.unijourneybackend.modules.examination_appeal.domain.model.ExaminationAppeal;
import com.alex.unijourneybackend.modules.professor.domain.model.Professor;

@Service
public class CreateAppealHandler implements CommandHandler<CreateAppealCommand, AppealView> {

    private final ExaminationAppealRepositoryPort port;
    private final CourseRepositoryPort coursePort;
    private final ProfessorAppealAccess access;
    private final AppealViewAssembler assembler;
    private final Clock clock;
    private final DomainEventPublisher publisher;

    public CreateAppealHandler(
        ExaminationAppealRepositoryPort port,
        CourseRepositoryPort coursePort,
        ProfessorAppealAccess access,
        AppealViewAssembler assembler,
        Clock clock,
        DomainEventPublisher publisher
    ) {
        this.port = port;
        this.coursePort = coursePort;
        this.access = access;
        this.assembler = assembler;
        this.clock = clock;
        this.publisher = publisher;
    }

    @Override
    @Transactional
    public AppealView handle(CreateAppealCommand command) {
        Professor professor = access.professor(command.username());
        LocalDate date = Objects.requireNonNull(command.date(), "date must not be null");

        CourseId courseId = new CourseId(Objects.requireNonNull(command.courseId(), "courseId must not be null"));
        Course course = coursePort
            .findById(courseId)
            .orElseThrow(() -> new NoSuchElementException("Course with id '%s' not found.".formatted(command.courseId())));

        CourseModuleId moduleId = command.moduleId() == null || command.moduleId().isBlank() ? null : new CourseModuleId(command.moduleId());
        if (course.isIntegrated() && moduleId == null)
            throw new StateConflictException("An integrated course is examined module by module: choose the module of the appeal.");
        if (!course.isIntegrated() && moduleId != null)
            throw new StateConflictException("This course has no modules.");

        ProfessorCode examiner = moduleId == null ? course.getProfessorCode() : course.requireModule(moduleId).professorCode();
        if (!professor.getProfessorCode().equals(examiner))
            throw new ResourceOwnershipException(moduleId == null
                ? "The course is not taught by the authenticated professor"
                : "The module is not taught by the authenticated professor");

        LocalDate today = LocalDate.now(clock);
        if (!date.isAfter(today))
            throw new StateConflictException("An appeal must be scheduled for a future date.");

        if (port.existsFor(courseId, moduleId, date))
            throw new StateConflictException(moduleId == null
                ? "An appeal for this course on this date already exists."
                : "An appeal for this module on this date already exists.");

        ExaminationAppeal appeal = moduleId == null
            ? ExaminationAppeal.of(course, command.description(), date)
            : ExaminationAppeal.ofModule(course, moduleId, command.description(), date);
        ExaminationAppeal saved = port.save(Objects.requireNonNull(appeal));
        publisher.publish(List.of(ExamAppealScheduledEvent.create(
            saved.getId(),
            course.getName(),
            moduleId == null ? null : course.requireModule(moduleId).name(),
            date)));
        return assembler.forProfessor(saved, today);
    }


}
