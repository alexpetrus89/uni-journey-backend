package com.alex.unijourneybackend.modules.professor_duty.application.query.getmyduties;

import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.professor_duty.application.readmodel.MyDutyView;
import com.alex.unijourneybackend.modules.professor_duty.application.service.ProfessorDutyService;

@Service
public class GetMyDutiesHandler implements QueryHandler<GetMyDutiesQuery, List<MyDutyView>> {

    private final ProfessorDutyService duties;

    public GetMyDutiesHandler(ProfessorDutyService duties) {
        this.duties = duties;
    }

    @Override
    public List<MyDutyView> handle(GetMyDutiesQuery query) {
        return duties.ofProfessor(Objects.requireNonNull(query.username(), "username must not be null"));
    }
}
