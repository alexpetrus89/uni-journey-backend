package com.alex.unijourneybackend.modules.examination_outcome.application.command.record;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.events.application.port.out.DomainEventPublisher;
import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.examination_appeal.application.support.ProfessorAppealAccess;
import com.alex.unijourneybackend.modules.examination_appeal.domain.model.ExaminationAppeal;
import com.alex.unijourneybackend.modules.examination_outcome.application.port.out.ExaminationOutcomeRepositoryPort;
import com.alex.unijourneybackend.modules.examination_outcome.application.readmodel.AppealOutcomeRow;
import com.alex.unijourneybackend.modules.examination_outcome.application.readmodel.AppealOutcomeRowAssembler;
import com.alex.unijourneybackend.modules.examination_outcome.domain.event.ExamOutcomeEvent;
import com.alex.unijourneybackend.modules.examination_outcome.domain.model.ExaminationOutcome;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

@Service
public class RecordOutcomeHandler implements CommandHandler<RecordOutcomeCommand, AppealOutcomeRow> {

    private final ExaminationOutcomeRepositoryPort port;
    private final StudentRepositoryPort studentPort;
    private final CourseRepositoryPort coursePort;
    private final ProfessorAppealAccess access;
    private final AppealOutcomeRowAssembler assembler;
    private final DomainEventPublisher publisher;
    private final Clock clock;

    public RecordOutcomeHandler(
        ExaminationOutcomeRepositoryPort port,
        StudentRepositoryPort studentPort,
        CourseRepositoryPort coursePort,
        ProfessorAppealAccess access,
        AppealOutcomeRowAssembler assembler,
        DomainEventPublisher publisher,
        Clock clock
    ) {
        this.port = port;
        this.studentPort = studentPort;
        this.coursePort = coursePort;
        this.access = access;
        this.assembler = assembler;
        this.publisher = publisher;
        this.clock = clock;
    }

    @Override
    @Transactional
    public AppealOutcomeRow handle(RecordOutcomeCommand command) {
        ExaminationAppeal appeal = access.managedAppeal(access.professor(command.username()), command.appealId());
        Register register = new Register(command.register());
        LocalDate today = LocalDate.now(clock);
        appeal.assertGradable(register, today);

        ExaminationOutcome outcome = port.findByAppealId(Objects.requireNonNull(appeal.getId())).stream()
            .filter(o -> o.getRegister().equals(register))
            .findFirst()
            .orElseGet(() -> ExaminationOutcome.pending(appeal.getId(), register));

        outcome.recordResult(command.present(), command.grade(), command.withHonors());   // rifiuta se già chiuso
        ExaminationOutcome saved = port.save(Objects.requireNonNull(outcome));

        Student student = studentPort.findByRegisters(List.of(register)).stream().findFirst().orElse(null);
        if (student != null) publishOutcomeEvent(student, appeal, saved);
        return assembler.assembleOne(appeal, saved, student, today);
    }

    private void publishOutcomeEvent(Student student, ExaminationAppeal appeal, ExaminationOutcome outcome) {
        String courseName = coursePort.findById(Objects.requireNonNull(appeal.getCourseId()))
            .map(course -> course.getName()) // NOSONAR java:S1612
            .orElse("your exam");
        String result;
        if (outcome.isPresent()) {
            String honors = outcome.isWithHonors() ? " cum laude" : "";
            result = outcome.getGrade() + honors + "/30";
        } else {
            result = "absent";
        }
        ExamOutcomeEvent event = ExamOutcomeEvent.create(
            student.getUsername(),
            "Result for \"" + courseName + "\" (" + appeal.getDate() + "): " + result + ".");
        publisher.publish(Objects.requireNonNull(List.of(event)));
    }


}
