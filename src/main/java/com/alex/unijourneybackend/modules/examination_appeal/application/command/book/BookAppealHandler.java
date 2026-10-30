package com.alex.unijourneybackend.modules.examination_appeal.application.command.book;

import java.time.Clock;
import java.time.LocalDate;
import java.util.NoSuchElementException;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.common.events.application.port.out.DomainEventPublisher;
import com.alex.unijourneybackend.modules.examination.application.port.out.ExaminationRepositoryPort;
import com.alex.unijourneybackend.modules.examination_appeal.application.assembler.ExaminationAppealAssembler;
import com.alex.unijourneybackend.modules.examination_appeal.application.port.out.ExaminationAppealRepositoryPort;
import com.alex.unijourneybackend.modules.examination_appeal.application.support.AbstractExaminationAppealApplicationService;
import com.alex.unijourneybackend.modules.examination_appeal.domain.model.ExaminationAppeal;
import com.alex.unijourneybackend.modules.examination_appeal.web.dto.ExaminationAppealDto;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;

@Service
public class BookAppealHandler
    extends AbstractExaminationAppealApplicationService
    implements CommandHandler<BookAppealCommand, ExaminationAppealDto> {

    private final ExaminationAppealRepositoryPort port;
    private final ExaminationRepositoryPort examinationPort;
    private final StudentRepositoryPort studentPort;
    private final ExaminationAppealAssembler assembler;
    private final Clock clock;

    public BookAppealHandler(
        ExaminationAppealRepositoryPort port,
        ExaminationRepositoryPort examinationPort,
        StudentRepositoryPort studentPort,
        ExaminationAppealAssembler assembler,
        Clock clock,
        DomainEventPublisher publisher
    ) {
        super(publisher);
        this.port = port;
        this.examinationPort = examinationPort;
        this.studentPort = studentPort;
        this.assembler = assembler;
        this.clock = clock;
    }

    @Override
    @Transactional
    public ExaminationAppealDto handle(BookAppealCommand command) {
        Objects.requireNonNull(command.appealId(), "appeal  Id must not be null");

        Student student = studentPort.findByUsername(Objects.requireNonNull(command.username(), "username must not be null"))
            .orElseThrow(() -> new NoSuchElementException("Student with username '%s' not found.".formatted(command.username())));

        ExaminationAppeal appeal = port
            .findById(Objects.requireNonNull(command.appealId(), "appeal Id must not be null"))
            .orElseThrow(() -> new NoSuchElementException("Examination appeal with id '%s' not found.".formatted(command.appealId())));

        if (!student.hasCourseInStudyPlan(appeal.getCourseId()))
            throw new StateConflictException("The course of this appeal is not in the student's study plan.");

        if (examinationPort.existsByRegisterAndCourseId(
            Objects.requireNonNull(student.getRegister()),
            Objects.requireNonNull(appeal.getCourseId())))
            throw new StateConflictException("The student has already passed this course.");

        appeal.book(student.getRegister(), LocalDate.now(clock));      // data futura e non già prenotato

        ExaminationAppealDto dto = assembler.assemble(port.save(appeal));
        publishAppealBookedEvent(student, dto.getCourse());
        return dto;
    }


}
