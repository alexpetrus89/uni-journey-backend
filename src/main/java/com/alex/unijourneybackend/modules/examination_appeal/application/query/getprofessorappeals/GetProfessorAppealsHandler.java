package com.alex.unijourneybackend.modules.examination_appeal.application.query.getprofessorappeals;

import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.examination_appeal.application.assembler.ExaminationAppealAssembler;
import com.alex.unijourneybackend.modules.examination_appeal.application.port.out.ExaminationAppealRepositoryPort;
import com.alex.unijourneybackend.modules.examination_appeal.application.support.ProfessorAppealAccess;
import com.alex.unijourneybackend.modules.examination_appeal.domain.model.ExaminationAppeal;
import com.alex.unijourneybackend.modules.examination_appeal.web.dto.ExaminationAppealDto;
import com.alex.unijourneybackend.modules.examination_appeal.web.dto.ExaminationAppealDto.AppealStudentDto;
import com.alex.unijourneybackend.modules.professor.domain.model.Professor;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

@Service
public class GetProfessorAppealsHandler implements QueryHandler<GetProfessorAppealsQuery, List<ExaminationAppealDto>> {

    private final ExaminationAppealRepositoryPort port;
    private final StudentRepositoryPort studentPort;
    private final ProfessorAppealAccess access;
    private final ExaminationAppealAssembler assembler;

    public GetProfessorAppealsHandler(
        ExaminationAppealRepositoryPort port,
        StudentRepositoryPort studentPort,
        ProfessorAppealAccess access,
        ExaminationAppealAssembler assembler
    ) {
        this.port = port;
        this.studentPort = studentPort;
        this.access = access;
        this.assembler = assembler;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ExaminationAppealDto> handle(GetProfessorAppealsQuery query) {
        Professor professor = access.professor(query.username());
        List<ExaminationAppeal> appeals = port.findByProfessorCode(Objects.requireNonNull(professor.getProfessorCode()));

        Set<Register> registers = appeals.stream()
            .flatMap(a -> a.getRegisters().stream())
            .collect(Collectors.toSet());
        Map<Register, Student> students = studentPort.findByRegisters(registers).stream()
            .collect(Collectors.toMap(Student::getRegister, Function.identity(), (a, b) -> a));

        Map<Long, ExaminationAppeal> byId = appeals.stream()
            .collect(Collectors.toMap(ExaminationAppeal::getId, Function.identity()));

        List<ExaminationAppealDto> dtos = assembler.assembleAll(appeals);
        dtos.forEach(dto -> dto.setStudents(toStudents(byId.get(dto.getId()), students)));
        return dtos;
    }

    private static Set<AppealStudentDto> toStudents(ExaminationAppeal appeal, Map<Register, Student> students) {
        return appeal.getRegisters().stream()
            .map(r -> {
                Student s = students.get(r);
                return new AppealStudentDto(r.value(), s != null ? s.getFirstName() : null, s != null ? s.getLastName() : null);
            })
            .sorted(Comparator.comparing(AppealStudentDto::register))
            .collect(Collectors.toCollection(LinkedHashSet::new));
    }


}
