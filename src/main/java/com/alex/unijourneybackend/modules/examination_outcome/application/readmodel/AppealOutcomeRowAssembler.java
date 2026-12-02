package com.alex.unijourneybackend.modules.examination_outcome.application.readmodel;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.examination_appeal.domain.model.ExaminationAppeal;
import com.alex.unijourneybackend.modules.examination_outcome.domain.model.ExaminationOutcome;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

/** Builds the professor's appeal report: one {@link AppealOutcomeRow} per booked student. */
@Component
public class AppealOutcomeRowAssembler {

    private final StudentRepositoryPort studentPort;

    public AppealOutcomeRowAssembler(StudentRepositoryPort studentPort) {
        this.studentPort = studentPort;
    }

    public List<AppealOutcomeRow> assemble(ExaminationAppeal appeal, Collection<ExaminationOutcome> outcomes, LocalDate today) {
        Map<Register, ExaminationOutcome> byRegister = outcomes.stream()
            .collect(Collectors.toMap(outcome -> outcome.getRegister(), Function.identity(), (a, b) -> a)); // NOSONAR java:S1612
        Map<Register, Student> students = studentPort.findByRegisters(appeal.getRegisters()).stream()
            .collect(Collectors.toMap(student -> student.getRegister(), Function.identity(), (a, b) -> a)); // NOSONAR java:S1612
        return appeal.getRegisters().stream()
            .sorted(Comparator.comparing(r -> r.value())) // NOSONAR java:S1612
            .map(r -> toRow(appeal, r, students.get(r), byRegister.get(r), today))
            .toList();
    }

    public AppealOutcomeRow assembleOne(ExaminationAppeal appeal, ExaminationOutcome outcome, Student student, LocalDate today) {
        return toRow(appeal, outcome.getRegister(), student, outcome, today);
    }

    private static AppealOutcomeRow toRow(
        ExaminationAppeal appeal, Register register, Student student, ExaminationOutcome outcome, LocalDate today
    ) {
        String firstName = student != null ? student.getFirstName() : null;
        String lastName = student != null ? student.getLastName() : null;
        Set<OutcomeAction> actions = EnumSet.noneOf(OutcomeAction.class);
        if (appeal.isGradable(today) && (outcome == null || outcome.canBeRegraded()))
            actions.add(OutcomeAction.RECORD);
        if (outcome == null)
            return new AppealOutcomeRow(appeal.getId(), register.value(), firstName, lastName,
                null, false, false, 0, false, false, null, actions);
        return new AppealOutcomeRow(appeal.getId(), register.value(), firstName, lastName,
            outcome.getId(), outcome.isGraded(), outcome.isPresent(), outcome.getGrade(), outcome.isWithHonors(),
            outcome.isResolved(), outcome.getMessage(), actions);
    }
}
