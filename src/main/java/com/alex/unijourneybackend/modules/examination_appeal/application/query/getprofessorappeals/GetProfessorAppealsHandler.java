package com.alex.unijourneybackend.modules.examination_appeal.application.query.getprofessorappeals;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.modules.examination_appeal.application.port.out.ExaminationAppealRepositoryPort;
import com.alex.unijourneybackend.modules.examination_appeal.application.readmodel.AppealView;
import com.alex.unijourneybackend.modules.examination_appeal.application.readmodel.AppealViewAssembler;
import com.alex.unijourneybackend.modules.examination_appeal.application.support.ProfessorAppealAccess;
import com.alex.unijourneybackend.modules.examination_appeal.domain.model.ExaminationAppeal;
import com.alex.unijourneybackend.modules.professor.domain.model.Professor;

@Service
public class GetProfessorAppealsHandler implements QueryHandler<GetProfessorAppealsQuery, PageResult<AppealView>> {

    private final ExaminationAppealRepositoryPort port;
    private final ProfessorAppealAccess access;
    private final AppealViewAssembler assembler;
    private final Clock clock;

    public GetProfessorAppealsHandler(
        ExaminationAppealRepositoryPort port,
        ProfessorAppealAccess access,
        AppealViewAssembler assembler,
        Clock clock
    ) {
        this.port = port;
        this.access = access;
        this.assembler = assembler;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<AppealView> handle(GetProfessorAppealsQuery query) {
        Professor professor = access.professor(query.username());
        LocalDate today = LocalDate.now(clock);
        PageResult<ExaminationAppeal> page = port.findByProfessorCode(
            Objects.requireNonNull(professor.getProfessorCode()), query.filter(), today, query.page());
        return new PageResult<>(assembler.forProfessor(page.content(), today), page.totalElements());
    }


}
