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
import java.util.Objects;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.examination_appeal.domain.model.ExaminationAppeal;
import com.alex.unijourneybackend.modules.examination_outcome.domain.model.ExaminationOutcome;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** Builds the professor's appeal report: one {@link AppealOutcomeRow} per booked student. */
@Component
public class AppealOutcomeRowAssembler {

    private final StudentRepositoryPort studentPort;
    private final AccountDirectory accounts;

    public AppealOutcomeRowAssembler(StudentRepositoryPort studentPort, AccountDirectory accounts) {
        this.studentPort = studentPort;
        this.accounts = accounts;
    }

    public List<AppealOutcomeRow> assemble(ExaminationAppeal appeal, Collection<ExaminationOutcome> outcomes, LocalDate today) {
        Map<Register, ExaminationOutcome> byRegister = outcomes.stream()
            .collect(Collectors.toMap(outcome -> outcome.getRegister(), Function.identity(), (a, b) -> a)); // NOSONAR java:S1612
        List<Student> booked = studentPort.findByRegisters(appeal.getRegisters());
        Map<UserId, AccountSummary> byAccount = accounts.findAllById(booked.stream().map(booker -> Objects.requireNonNull(booker).getId()).toList());
        Map<Register, AccountSummary> students = booked.stream()
            .filter(student -> byAccount.containsKey(student.getId()))
            .collect(Collectors.toMap(booker -> Objects.requireNonNull(booker).getRegister(), student -> byAccount.get(student.getId()), (a, b) -> a));
        return appeal.getRegisters().stream()
            .sorted(Comparator.comparing(r -> r.value())) // NOSONAR java:S1612
            .map(r -> toRow(appeal, r, students.get(r), byRegister.get(r), today))
            .toList();
    }

    /** @param student the account of the student (names), null if unknown */
    public AppealOutcomeRow assembleOne(ExaminationAppeal appeal, ExaminationOutcome outcome, AccountSummary student, LocalDate today) {
        return toRow(appeal, outcome.getRegister(), student, outcome, today);
    }

    private static AppealOutcomeRow toRow(
        ExaminationAppeal appeal, Register register, AccountSummary student, ExaminationOutcome outcome, LocalDate today
    ) {
        String firstName = student != null ? student.firstName() : null;
        String lastName = student != null ? student.lastName() : null;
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
