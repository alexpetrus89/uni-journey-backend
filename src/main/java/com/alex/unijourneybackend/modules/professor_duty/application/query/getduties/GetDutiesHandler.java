package com.alex.unijourneybackend.modules.professor_duty.application.query.getduties;

import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.professor_duty.application.readmodel.DutyView;
import com.alex.unijourneybackend.modules.professor_duty.application.service.ProfessorDutyService;

@Service
public class GetDutiesHandler implements QueryHandler<GetDutiesQuery, List<DutyView>> {

    private final ProfessorDutyService duties;

    public GetDutiesHandler(ProfessorDutyService duties) {
        this.duties = duties;
    }

    @Override
    public List<DutyView> handle(GetDutiesQuery query) {
        return duties.ofDegreeCourse(Objects.requireNonNull(query.degreeCourseName(), "degreeCourseName must not be null"));
    }
}
