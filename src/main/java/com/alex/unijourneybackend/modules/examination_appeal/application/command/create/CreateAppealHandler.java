package com.alex.unijourneybackend.modules.examination_appeal.application.command.create;

import java.time.Clock;
import java.time.LocalDate;
import java.util.NoSuchElementException;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.domain.exception.ResourceOwnershipException;
import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.examination_appeal.application.assembler.ExaminationAppealAssembler;
import com.alex.unijourneybackend.modules.examination_appeal.application.port.out.ExaminationAppealRepositoryPort;
import com.alex.unijourneybackend.modules.examination_appeal.application.support.ProfessorAppealAccess;
import com.alex.unijourneybackend.modules.examination_appeal.domain.model.ExaminationAppeal;
import com.alex.unijourneybackend.modules.examination_appeal.web.dto.ExaminationAppealDto;
import com.alex.unijourneybackend.modules.professor.domain.model.Professor;

@Service
public class CreateAppealHandler implements CommandHandler<CreateAppealCommand, ExaminationAppealDto> {

    private final ExaminationAppealRepositoryPort port;
    private final CourseRepositoryPort coursePort;
    private final ProfessorAppealAccess access;
    private final ExaminationAppealAssembler assembler;
    private final Clock clock;

    public CreateAppealHandler(
        ExaminationAppealRepositoryPort port,
        CourseRepositoryPort coursePort,
        ProfessorAppealAccess access,
        ExaminationAppealAssembler assembler,
        Clock clock
    ) {
        this.port = port;
        this.coursePort = coursePort;
        this.access = access;
        this.assembler = assembler;
        this.clock = clock;
    }

    @Override
    @Transactional
    public ExaminationAppealDto handle(CreateAppealCommand command) {
        Professor professor = access.professor(command.username());
        LocalDate date = Objects.requireNonNull(command.date(), "date must not be null");

        CourseId courseId = new CourseId(Objects.requireNonNull(command.courseId(), "courseId must not be null"));
        Course course = coursePort
            .findById(courseId)
            .orElseThrow(() -> new NoSuchElementException("Course with id '%s' not found.".formatted(command.courseId())));

        if (!professor.getProfessorCode().equals(course.getProfessorCode()))
            throw new ResourceOwnershipException("The course is not taught by the authenticated professor");

        if (!date.isAfter(LocalDate.now(clock)))
            throw new StateConflictException("An appeal must be scheduled for a future date.");

        if (port.findByCourseIdAndDate(courseId, date).isPresent())
            throw new StateConflictException("An appeal for this course on this date already exists.");

        ExaminationAppeal appeal = ExaminationAppeal.of(course, command.description(), date);
        return assembler.assemble(port.save(Objects.requireNonNull(appeal)));
    }


}
