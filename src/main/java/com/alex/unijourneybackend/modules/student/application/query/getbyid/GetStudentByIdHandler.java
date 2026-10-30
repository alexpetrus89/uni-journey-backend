package com.alex.unijourneybackend.modules.student.application.query.getbyid;

import java.util.Objects;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.common.application.query.getbyid.AbstractGetByIdApplicationService;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.domain.model.DegreeCourse;
import com.alex.unijourneybackend.modules.student.application.assembler.StudyPlanResponseAssembler;
import com.alex.unijourneybackend.modules.student.application.mapper.StudentMapper;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.web.dto.response.StudentResponse;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

@Service
public class GetStudentByIdHandler
    extends AbstractGetByIdApplicationService<UserId, Student, StudentResponse>
    implements QueryHandler<GetStudentByIdQuery, StudentResponse> {


    private final StudentRepositoryPort port;
    private final DegreeCourseRepositoryPort degreeCoursePort;
    private final StudyPlanResponseAssembler assembler;
    private final StudentMapper mapper;

    public GetStudentByIdHandler(
        StudentRepositoryPort port,
        DegreeCourseRepositoryPort degreeCoursePort,
        StudyPlanResponseAssembler assembler,
        StudentMapper mapper
    ) {
        this.port = port;
        this.degreeCoursePort = degreeCoursePort;
        this.assembler = assembler;
        this.mapper = mapper;
    }

    @Override
    @Transactional(readOnly = true)
    public StudentResponse handle(GetStudentByIdQuery query) {
        return getById(query.id());
    }


    @Override
    protected Optional<Student> findById(UserId id) {
        return port.findById(Objects.requireNonNull(id, "id cannot be null"));
    }

    @Override
    protected StudentResponse toResponse(Student student) {
        DegreeCourse degreeCourse = degreeCoursePort
            .findById(Objects.requireNonNull(student.getDegreeCourseId(), "Degree course ID cannot be null"))
            .orElse(null);
        return mapper.toResponse(student, degreeCourse, assembler.assemble(student.getStudyPlan()));
    }

    @Override
    protected String entityName() {
        return "Student";
    }


}