package com.alex.unijourneybackend.modules.student.application.query.getstudents;

import java.util.Objects;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.common.application.query.getpaged.AbstractGetPagedApplicationService;
import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.domain.model.DegreeCourse;
import com.alex.unijourneybackend.modules.study_plan.application.readmodel.StudyPlanViewAssembler;
import com.alex.unijourneybackend.modules.student.application.mapper.StudentMapper;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.application.readmodel.StudentView;

@Component
public class GetStudentsHandler
    extends AbstractGetPagedApplicationService<Student, StudentView>
    implements QueryHandler<GetStudentsQuery, PageResult<StudentView>> {

    private final StudentRepositoryPort port;
    private final DegreeCourseRepositoryPort degreeCoursePort;
    private final StudyPlanViewAssembler assembler;
    private final StudentMapper mapper;

    public GetStudentsHandler(
        StudentRepositoryPort port,
        DegreeCourseRepositoryPort degreeCoursePort,
        StudyPlanViewAssembler assembler,
        StudentMapper mapper
    ) {
        this.port = port;
        this.degreeCoursePort = degreeCoursePort;
        this.assembler = assembler;
        this.mapper = mapper;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<StudentView> handle(GetStudentsQuery query) {
        return getPaged(query.pageQuery());
    }

    @Override
    protected PageResult<Student> findAll(PageQuery pageQuery) {
        return port.findAll(Objects.requireNonNull(pageQuery));
    }

    @Override
    protected StudentView toResponse(Student student) {
        DegreeCourse degreeCourse = degreeCoursePort
            .findById(Objects.requireNonNull(student.getDegreeCourseId(), "Degree Course Id cannot be null"))
            .orElseThrow(null);
        return mapper.toResponse(student, degreeCourse, assembler.plain(student.getStudyPlan()));
    }


}

