package com.alex.unijourneybackend.modules.examination_outcome.application.assembler;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.examination_appeal.domain.model.ExaminationAppeal;
import com.alex.unijourneybackend.modules.examination_outcome.domain.model.ExaminationOutcome;
import com.alex.unijourneybackend.modules.examination_outcome.web.dto.AppealOutcomeResponse;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

/** Costruisce il verbale di un appello: prenotati + esiti registrati. */
@Component
public class AppealOutcomeAssembler {

    private final StudentRepositoryPort studentPort;

    public AppealOutcomeAssembler(StudentRepositoryPort studentPort) {
        this.studentPort = studentPort;
    }

    public List<AppealOutcomeResponse> assemble(ExaminationAppeal appeal, Collection<ExaminationOutcome> outcomes) {
        Map<Register, ExaminationOutcome> byRegister = outcomes.stream()
            .collect(Collectors.toMap(ExaminationOutcome::getRegister, Function.identity(), (a, b) -> a));
        Map<Register, Student> students = studentPort.findByRegisters(appeal.getRegisters()).stream()
            .collect(Collectors.toMap(Student::getRegister, Function.identity(), (a, b) -> a));

        return appeal.getRegisters().stream()
            .sorted(Comparator.comparing(Register::value))
            .map(r -> toRow(r, students.get(r), byRegister.get(r)))
            .toList();
    }

    public AppealOutcomeResponse assembleOne(ExaminationOutcome outcome, Student student) {
        return toRow(outcome.getRegister(), student, outcome);
    }

    private static AppealOutcomeResponse toRow(Register register, Student student, ExaminationOutcome outcome) {
        String firstName = student != null ? student.getFirstName() : null;
        String lastName = student != null ? student.getLastName() : null;
        if (outcome == null)
            return new AppealOutcomeResponse(register.value(), firstName, lastName, null, false, false, 0, false, false, null);
        return new AppealOutcomeResponse(
            register.value(), firstName, lastName, outcome.getId(), outcome.isGraded(), outcome.isPresent(),
            outcome.getGrade(), outcome.isWithHonors(), outcome.isResolved(), outcome.getMessage());
    }


}
