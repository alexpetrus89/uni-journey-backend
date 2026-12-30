package com.alex.unijourneybackend.modules.curriculum.application.query.getdraft;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.curriculum.application.readmodel.CurriculumDraftView;
import com.alex.unijourneybackend.modules.curriculum.application.service.CurriculumDesk;

@Service
public class GetCurriculumDraftHandler implements QueryHandler<GetCurriculumDraftQuery, CurriculumDraftView> {

    private final CurriculumDesk desk;

    public GetCurriculumDraftHandler(CurriculumDesk desk) {
        this.desk = desk;
    }

    @Override
    public CurriculumDraftView handle(GetCurriculumDraftQuery query) {
        return desk.draft(query.username(), query.id());
    }
}
