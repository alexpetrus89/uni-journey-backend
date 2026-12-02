package com.alex.unijourneybackend.modules.examination_outcome.application.query.getappealoutcomes;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.examination_appeal.application.support.ProfessorAppealAccess;
import com.alex.unijourneybackend.modules.examination_appeal.domain.model.ExaminationAppeal;
import com.alex.unijourneybackend.modules.examination_outcome.application.port.out.ExaminationOutcomeRepositoryPort;
import com.alex.unijourneybackend.modules.examination_outcome.application.readmodel.AppealOutcomeRow;
import com.alex.unijourneybackend.modules.examination_outcome.application.readmodel.AppealOutcomeRowAssembler;

@Service
public class GetAppealOutcomesHandler implements QueryHandler<GetAppealOutcomesQuery, List<AppealOutcomeRow>> {

    private final ExaminationOutcomeRepositoryPort port;
    private final ProfessorAppealAccess access;
    private final AppealOutcomeRowAssembler assembler;
    private final Clock clock;

    public GetAppealOutcomesHandler(
        ExaminationOutcomeRepositoryPort port,
        ProfessorAppealAccess access,
        AppealOutcomeRowAssembler assembler,
        Clock clock
    ) {
        this.port = port;
        this.access = access;
        this.assembler = assembler;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AppealOutcomeRow> handle(GetAppealOutcomesQuery query) {
        ExaminationAppeal appeal = access.managedAppeal(access.professor(query.username()), query.appealId());
        return assembler.assemble(appeal, port.findByAppealId(Objects.requireNonNull(appeal.getId())), LocalDate.now(clock));
    }
}
