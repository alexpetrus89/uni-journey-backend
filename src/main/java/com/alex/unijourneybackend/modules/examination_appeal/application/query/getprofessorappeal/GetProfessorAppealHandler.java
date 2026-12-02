package com.alex.unijourneybackend.modules.examination_appeal.application.query.getprofessorappeal;

import java.time.Clock;
import java.time.LocalDate;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.examination_appeal.application.readmodel.AppealView;
import com.alex.unijourneybackend.modules.examination_appeal.application.readmodel.AppealViewAssembler;
import com.alex.unijourneybackend.modules.examination_appeal.application.support.ProfessorAppealAccess;

@Service
public class GetProfessorAppealHandler implements QueryHandler<GetProfessorAppealQuery, AppealView> {

    private final ProfessorAppealAccess access;
    private final AppealViewAssembler assembler;
    private final Clock clock;

    public GetProfessorAppealHandler(ProfessorAppealAccess access, AppealViewAssembler assembler, Clock clock) {
        this.access = access;
        this.assembler = assembler;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public AppealView handle(GetProfessorAppealQuery query) {
        return assembler.forProfessor(
            access.managedAppeal(access.professor(query.username()), query.appealId()),
            LocalDate.now(clock));
    }


}
