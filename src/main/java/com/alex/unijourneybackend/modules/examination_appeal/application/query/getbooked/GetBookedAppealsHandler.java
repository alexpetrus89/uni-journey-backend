package com.alex.unijourneybackend.modules.examination_appeal.application.query.getbooked;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.examination_appeal.application.assembler.ExaminationAppealAssembler;
import com.alex.unijourneybackend.modules.examination_appeal.application.port.out.ExaminationAppealRepositoryPort;
import com.alex.unijourneybackend.modules.examination_appeal.web.dto.ExaminationAppealDto;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;

@Service
public class GetBookedAppealsHandler
    implements QueryHandler<GetBookedAppealsQuery, List<ExaminationAppealDto>> {

    private final ExaminationAppealRepositoryPort appealPort;
    private final StudentRepositoryPort studentPort;
    private final ExaminationAppealAssembler assembler;

    public GetBookedAppealsHandler(
        ExaminationAppealRepositoryPort appealPort,
        StudentRepositoryPort studentPort,
        ExaminationAppealAssembler assembler
    ) {
        this.appealPort = appealPort;
        this.studentPort = studentPort;
        this.assembler = assembler;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ExaminationAppealDto> handle(GetBookedAppealsQuery query) {
        Student student = studentPort
            .findByUsername(Objects.requireNonNull(query.username(), "Username must not be null"))
            .orElseThrow(() -> new NoSuchElementException("Student not found: " + query.username()));

        return assembler.assembleAll(appealPort.findBookedBy(Objects.requireNonNull(student.getRegister(), "Register must not be null")));
    }


}
