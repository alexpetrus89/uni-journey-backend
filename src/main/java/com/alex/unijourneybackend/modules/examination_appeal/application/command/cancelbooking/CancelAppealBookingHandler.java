package com.alex.unijourneybackend.modules.examination_appeal.application.command.cancelbooking;

import java.time.Clock;
import java.time.LocalDate;
import java.util.NoSuchElementException;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.events.application.port.out.DomainEventPublisher;
import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.examination_appeal.application.port.out.ExaminationAppealRepositoryPort;
import com.alex.unijourneybackend.modules.examination_appeal.application.support.AbstractExaminationAppealApplicationService;
import com.alex.unijourneybackend.modules.examination_appeal.domain.model.ExaminationAppeal;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;


@Service
public class CancelAppealBookingHandler
    extends AbstractExaminationAppealApplicationService
    implements CommandHandler<CancelAppealBookingCommand, Void> {

    private final ExaminationAppealRepositoryPort port;
    private final CourseRepositoryPort coursePort;
    private final StudentRepositoryPort studentPort;
    private final Clock clock;

    public CancelAppealBookingHandler(
        ExaminationAppealRepositoryPort port,
        CourseRepositoryPort coursePort,
        StudentRepositoryPort studentPort,
        DomainEventPublisher publisher,
        Clock clock
    ) {
        super(publisher);
        this.port = port;
        this.coursePort = coursePort;
        this.studentPort = studentPort;
        this.clock = clock;
    }

    @Override
    @Transactional
    public Void handle(CancelAppealBookingCommand command) {
        Objects.requireNonNull(command.appealId(), "appealId must not be null");

        Student student = studentPort
            .findByUsername(Objects.requireNonNull(command.username(), "Username must not be null"))
            .orElseThrow(() -> new NoSuchElementException("Student not found: " + command.username()));

        ExaminationAppeal appeal = port
            .findById(Objects.requireNonNull(command.appealId(), "appealId must not be null"))
            .orElseThrow(() -> new NoSuchElementException("Examination appeal with id '%s' not found.".formatted(command.appealId())));

        appeal.cancelBooking(student.getRegister(), LocalDate.now(clock));
        port.save(appeal);

        String courseName = coursePort
            .findById(Objects.requireNonNull(appeal.getCourseId(), "CourseId must not be null"))
            .map(course -> Objects.requireNonNull(course.getName()))
            .orElse("");

        publishAppealBookingCancelledEvent(command.username(), student, courseName);

        return null;
    }


}
