package com.alex.unijourneybackend.modules.prerequisite.application.query.getprerequisites;

import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.prerequisite.application.readmodel.CoursePrerequisitesView;
import com.alex.unijourneybackend.modules.prerequisite.application.service.PrerequisiteAdministration;

@Service
public class GetPrerequisitesHandler implements QueryHandler<GetPrerequisitesQuery, List<CoursePrerequisitesView>> {

    private final PrerequisiteAdministration prerequisites;

    public GetPrerequisitesHandler(PrerequisiteAdministration prerequisites) {
        this.prerequisites = prerequisites;
    }

    @Override
    public List<CoursePrerequisitesView> handle(GetPrerequisitesQuery query) {
        return prerequisites.ofDegreeCourse(Objects.requireNonNull(query.degreeCourseName(), "degreeCourseName must not be null"));
    }
}
