package com.alex.unijourneybackend.modules.examination_appeal.application.query.getbooked;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.examination_appeal.application.port.out.ExaminationAppealRepositoryPort;
import com.alex.unijourneybackend.modules.examination_appeal.application.readmodel.AppealView;
import com.alex.unijourneybackend.modules.examination_appeal.application.readmodel.AppealViewAssembler;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

@Service
public class GetBookedAppealsHandler
    implements QueryHandler<GetBookedAppealsQuery, List<AppealView>> {

    private final ExaminationAppealRepositoryPort appealPort;
    private final StudentRepositoryPort studentPort;
    private final AppealViewAssembler assembler;
    private final Clock clock;

    public GetBookedAppealsHandler(
        ExaminationAppealRepositoryPort appealPort,
        StudentRepositoryPort studentPort,
        AppealViewAssembler assembler,
        Clock clock
    ) {
        this.appealPort = appealPort;
        this.studentPort = studentPort;
        this.assembler = assembler;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AppealView> handle(GetBookedAppealsQuery query) {
        Student student = studentPort
            .findByUsername(Objects.requireNonNull(query.username(), "Username must not be null"))
            .orElseThrow(() -> new NoSuchElementException("Student not found: " + query.username()));

        Register register = Objects.requireNonNull(student.getRegister(), "Register must not be null");
        return assembler.forStudent(appealPort.findBookedBy(register), register, LocalDate.now(clock));
    }


}
