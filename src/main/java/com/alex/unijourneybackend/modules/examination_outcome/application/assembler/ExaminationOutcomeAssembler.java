package com.alex.unijourneybackend.modules.examination_outcome.application.assembler;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.examination_appeal.application.assembler.ExaminationAppealAssembler;
import com.alex.unijourneybackend.modules.examination_appeal.application.port.out.ExaminationAppealRepositoryPort;
import com.alex.unijourneybackend.modules.examination_appeal.web.dto.ExaminationAppealDto;
import com.alex.unijourneybackend.modules.examination_outcome.domain.model.ExaminationOutcome;
import com.alex.unijourneybackend.modules.examination_outcome.web.dto.ExaminationOutcomeDto;

@Component
public class ExaminationOutcomeAssembler {

    private final ExaminationAppealRepositoryPort appealPort;
    private final ExaminationAppealAssembler appealAssembler;

    public ExaminationOutcomeAssembler(ExaminationAppealRepositoryPort appealPort, ExaminationAppealAssembler appealAssembler) {
        this.appealPort = appealPort;
        this.appealAssembler = appealAssembler;
    }

    public ExaminationOutcomeDto assemble(ExaminationOutcome outcome) {
        return assembleAll(List.of(outcome)).get(0);
    }

    public List<ExaminationOutcomeDto> assembleAll(Collection<ExaminationOutcome> outcomes) {
        if (outcomes.isEmpty()) return List.of();

        Set<Long> appealIds = outcomes
            .stream()
            .map(outcome -> Objects.requireNonNull(outcome.getAppealId(), "Appeal ID cannot be null for outcome " + outcome.getId()))
            .collect(Collectors.toSet());

        Map<Long, ExaminationAppealDto> appeals = appealAssembler
            .assembleAll(appealPort.findAllByIds(Objects.requireNonNull(appealIds)))
            .stream()
            .collect(Collectors.toMap(appeal -> Objects.requireNonNull(appeal).getId(), appeal -> appeal));

        return outcomes.stream().map(o -> toDto(o, appeals.get(o.getAppealId()))).toList();
    }

    private ExaminationOutcomeDto toDto(ExaminationOutcome outcome, ExaminationAppealDto appeal) {
        if (appeal == null)
            throw new IllegalStateException("Appeal not found for outcome " + outcome.getId());

        ExaminationOutcomeDto dto = new ExaminationOutcomeDto(outcome.getId(), appeal, outcome.getRegister().value());
        dto.setGrade(outcome.getGrade());
        dto.setPresent(outcome.isPresent());
        dto.setWithHonors(outcome.isWithHonors());
        dto.setAccepted(outcome.isResolved());
        dto.setMessage(outcome.getMessage());
        return dto;
    }


}