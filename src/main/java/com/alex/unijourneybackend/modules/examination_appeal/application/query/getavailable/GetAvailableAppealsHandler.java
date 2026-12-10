package com.alex.unijourneybackend.modules.examination_appeal.application.query.getavailable;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.common.domain.time.AcademicYear;
import com.alex.unijourneybackend.modules.examination.application.port.out.ExaminationRepositoryPort;
import com.alex.unijourneybackend.modules.examination.application.port.out.ModuleResultRepositoryPort;
import com.alex.unijourneybackend.modules.examination.domain.model.ModuleResult;
import com.alex.unijourneybackend.modules.examination_appeal.domain.model.ExaminationAppeal;
import com.alex.unijourneybackend.modules.examination_appeal.application.port.out.ExaminationAppealRepositoryPort;
import com.alex.unijourneybackend.modules.examination_appeal.application.readmodel.AppealView;
import com.alex.unijourneybackend.modules.examination_appeal.application.readmodel.AppealViewAssembler;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;


@Service
public class GetAvailableAppealsHandler
    implements QueryHandler<GetAvailableAppealsQuery, List<AppealView>> {

    private final ExaminationAppealRepositoryPort appealPort;
    private final ExaminationRepositoryPort examinationPort;
    private final StudentRepositoryPort studentPort;
    private final AppealViewAssembler assembler;
    private final Clock clock;
    private final ModuleResultRepositoryPort moduleResultPort;

    public GetAvailableAppealsHandler(
        ExaminationAppealRepositoryPort appealPort,
        ExaminationRepositoryPort examinationPort,
        StudentRepositoryPort studentPort,
        AppealViewAssembler assembler,
        Clock clock,
        ModuleResultRepositoryPort moduleResultPort
    ) {
        this.moduleResultPort = moduleResultPort;
        this.appealPort = appealPort;
        this.examinationPort = examinationPort;
        this.studentPort = studentPort;
        this.assembler = assembler;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AppealView> handle(GetAvailableAppealsQuery query) {

        Student student = studentPort
            .findByUsername(Objects.requireNonNull(query.username(), "username must not be null"))
            .orElseThrow(() -> new NoSuchElementException("Student with username '%s' not found.".formatted(query.username())));
        if (!student.isActive()) return List.of();   // a closed career books nothing

        Register register = Objects.requireNonNull(student.getRegister(), "Register must not be null");

        Set<CourseId> alreadyPassed = examinationPort
            .findByRegister(register)
            .stream()
            .map(examination -> Objects.requireNonNull(examination.getCourseId(), "CourseId must not be null"))
            .collect(Collectors.toSet());

        List<CourseId> candidates = student
            .getStudyPlan()
            .getCourseIds()
            .stream()
            .filter(id -> !alreadyPassed.contains(id))
            .toList();

        Objects.requireNonNull(candidates);
        LocalDate today = Objects.requireNonNull(LocalDate.now(clock));

        // modules of integrated courses already passed in the academic year of the appeal
        List<ModuleResult> moduleResults = moduleResultPort.findByRegister(register);
        List<ExaminationAppeal> available = appealPort.findAvailableFor(register, candidates, today).stream()
            .filter(appeal -> !appeal.isForModule() || moduleResults.stream().noneMatch(result ->
                result.getModuleId().equals(appeal.getModuleId()) && result.isValidIn(AcademicYear.of(appeal.getDate()))))
            .toList();

        return assembler.forStudent(available, register, today);
    }


}
