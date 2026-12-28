package com.alex.unijourneybackend.modules.course.application.query.getassignments;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.application.readmodel.CourseAssignmentAssembler;
import com.alex.unijourneybackend.modules.course.application.readmodel.CourseAssignmentView;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.domain.model.DegreeCourse;

@Service
public class GetCourseAssignmentsHandler implements QueryHandler<GetCourseAssignmentsQuery, List<CourseAssignmentView>> {

    private final CourseRepositoryPort coursePort;
    private final DegreeCourseRepositoryPort degreeCoursePort;
    private final CourseAssignmentAssembler assembler;

    public GetCourseAssignmentsHandler(
        CourseRepositoryPort coursePort,
        DegreeCourseRepositoryPort degreeCoursePort,
        CourseAssignmentAssembler assembler
    ) {
        this.coursePort = coursePort;
        this.degreeCoursePort = degreeCoursePort;
        this.assembler = assembler;
    }

    @Override
    @Transactional(readOnly = true)
    public List<CourseAssignmentView> handle(GetCourseAssignmentsQuery query) {
        String name = Objects.requireNonNull(query.degreeCourseName(), "degreeCourseName must not be null");
        DegreeCourse degreeCourse = degreeCoursePort
            .findByName(name)
            .orElseThrow(() -> new NoSuchElementException("Degree course '%s' not found.".formatted(name)));
        // a curriculum is a few dozen courses, already sorted by year and name
        return assembler.assemble(coursePort.findByDegreeCourseId(PageQuery.unpaged(), degreeCourse.getId()).content());
    }
}
