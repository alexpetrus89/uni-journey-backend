package com.alex.unijourneybackend.modules.curriculum.application.query.getdesk;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.curriculum.application.readmodel.CurriculumDeskView;
import com.alex.unijourneybackend.modules.curriculum.application.service.CurriculumDesk;

@Service
public class GetCurriculumDeskHandler implements QueryHandler<GetCurriculumDeskQuery, CurriculumDeskView> {

    private final CurriculumDesk desk;

    public GetCurriculumDeskHandler(CurriculumDesk desk) {
        this.desk = desk;
    }

    @Override
    public CurriculumDeskView handle(GetCurriculumDeskQuery query) {
        return desk.ofDegreeCourse(query.username(), query.degreeCourse());
    }
}
