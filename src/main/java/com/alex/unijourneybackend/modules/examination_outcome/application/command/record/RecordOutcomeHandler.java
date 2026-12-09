package com.alex.unijourneybackend.modules.examination_outcome.application.command.record;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.domain.exception.ConflictOfInterestException;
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
import com.alex.unijourneybackend.modules.professor.domain.model.Professor;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;

@Service
public class RecordOutcomeHandler implements CommandHandler<RecordOutcomeCommand, AppealOutcomeRow> {

    private final ExaminationOutcomeRepositoryPort port;
    private final StudentRepositoryPort studentPort;
    private final CourseRepositoryPort coursePort;
    private final ProfessorAppealAccess access;
    private final AppealOutcomeRowAssembler assembler;
    private final DomainEventPublisher publisher;
    private final Clock clock;
    private final AccountDirectory accounts;

    public RecordOutcomeHandler(
        ExaminationOutcomeRepositoryPort port,
        StudentRepositoryPort studentPort,
        CourseRepositoryPort coursePort,
        ProfessorAppealAccess access,
        AppealOutcomeRowAssembler assembler,
        DomainEventPublisher publisher,
        Clock clock,
        AccountDirectory accounts
    ) {
        this.accounts = accounts;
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
        Professor professor = access.professor(command.username());
        ExaminationAppeal appeal = access.managedAppeal(professor, command.appealId());
        Register register = new Register(command.register());
        LocalDate today = LocalDate.now(clock);
        appeal.assertGradable(register, today);

        Student student = studentPort.findByRegisters(List.of(register)).stream().findFirst().orElse(null);
        // conflict of interest: a professor who is also a student cannot grade themselves
        if (student != null && student.getId().equals(professor.getId()))
            throw new ConflictOfInterestException("You cannot record a result for your own register " + register.value() + ".");

        ExaminationOutcome outcome = port
            .findByAppealId(Objects.requireNonNull(appeal.getId())).stream()
            .filter(o -> o.getRegister().equals(register))
            .findFirst()
            .orElseGet(() -> ExaminationOutcome.pending(appeal.getId(), register));

        outcome.recordResult(command.present(), command.grade(), command.withHonors());   // rifiuta se già chiuso
        ExaminationOutcome saved = port.save(Objects.requireNonNull(outcome));

        AccountSummary account = student == null ? null : accounts.findById(student.getId()).orElse(null);
        if (account != null) publishOutcomeEvent(account, appeal, saved);
        return assembler.assembleOne(appeal, saved, account, today);
    }

    private void publishOutcomeEvent(AccountSummary student, ExaminationAppeal appeal, ExaminationOutcome outcome) {
        String courseName = coursePort.findById(Objects.requireNonNull(appeal.getCourseId()))
            .map(course -> course.getName()) // NOSONAR java:S1612
            .orElse("your exam");
        String result;
        if (outcome.isPresent()) {
            String honors = outcome.isWithHonors() ? " cum laude" : "";
            result = outcome.getGrade() + "/30" + honors;
        } else {
            result = "absent";
        }
        ExamOutcomeEvent event = ExamOutcomeEvent.create(
            student.username(),
            "Result for \"" + courseName + "\" (" + appeal.getDate() + "): " + result + ".");
        publisher.publish(Objects.requireNonNull(List.of(event)));
    }


}
