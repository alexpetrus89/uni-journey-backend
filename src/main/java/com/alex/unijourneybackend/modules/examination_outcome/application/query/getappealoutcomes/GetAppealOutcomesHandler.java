package com.alex.unijourneybackend.modules.examination_outcome.application.query.getappealoutcomes;

import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.examination_appeal.application.support.ProfessorAppealAccess;
import com.alex.unijourneybackend.modules.examination_appeal.domain.model.ExaminationAppeal;
import com.alex.unijourneybackend.modules.examination_outcome.application.assembler.AppealOutcomeAssembler;
import com.alex.unijourneybackend.modules.examination_outcome.application.port.out.ExaminationOutcomeRepositoryPort;
import com.alex.unijourneybackend.modules.examination_outcome.web.dto.AppealOutcomeResponse;

@Service
public class GetAppealOutcomesHandler implements QueryHandler<GetAppealOutcomesQuery, List<AppealOutcomeResponse>> {

    private final ExaminationOutcomeRepositoryPort port;
    private final ProfessorAppealAccess access;
    private final AppealOutcomeAssembler assembler;

    public GetAppealOutcomesHandler(
        ExaminationOutcomeRepositoryPort port,
        ProfessorAppealAccess access,
        AppealOutcomeAssembler assembler
    ) {
        this.port = port;
        this.access = access;
        this.assembler = assembler;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AppealOutcomeResponse> handle(GetAppealOutcomesQuery query) {
        ExaminationAppeal appeal = access.managedAppeal(access.professor(query.username()), query.appealId());
        return assembler.assemble(appeal, port.findByAppealId(Objects.requireNonNull(appeal.getId())));
    }


}
