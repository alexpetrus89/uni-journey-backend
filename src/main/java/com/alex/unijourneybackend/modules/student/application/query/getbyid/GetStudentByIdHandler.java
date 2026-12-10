package com.alex.unijourneybackend.modules.student.application.query.getbyid;

import java.util.Objects;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.common.application.query.getbyid.AbstractGetByIdApplicationService;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.domain.model.DegreeCourse;
import com.alex.unijourneybackend.modules.student.application.readmodel.StudyPlanViewAssembler;
import com.alex.unijourneybackend.modules.student.application.mapper.StudentMapper;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.application.readmodel.CareerViewAssembler;
import com.alex.unijourneybackend.modules.student.application.readmodel.StudentView;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

@Service
public class GetStudentByIdHandler
    extends AbstractGetByIdApplicationService<UserId, Student, StudentView>
    implements QueryHandler<GetStudentByIdQuery, StudentView> {


    private final StudentRepositoryPort port;
    private final DegreeCourseRepositoryPort degreeCoursePort;
    private final StudyPlanViewAssembler assembler;
    private final StudentMapper mapper;
    private final CareerViewAssembler careers;
    private final AccountDirectory accounts;

    public GetStudentByIdHandler(
        StudentRepositoryPort port,
        DegreeCourseRepositoryPort degreeCoursePort,
        StudyPlanViewAssembler assembler,
        StudentMapper mapper,
        CareerViewAssembler careers,
        AccountDirectory accounts
    ) {
        this.port = port;
        this.accounts = accounts;
        this.degreeCoursePort = degreeCoursePort;
        this.assembler = assembler;
        this.mapper = mapper;
        this.careers = careers;
    }

    @Override
    @Transactional(readOnly = true)
    public StudentView handle(GetStudentByIdQuery query) {
        return getById(query.id());
    }


    @Override
    protected Optional<Student> findById(UserId id) {
        return port.findById(Objects.requireNonNull(id, "id cannot be null"));
    }

    @Override
    protected StudentView toResponse(Student student) {
        DegreeCourse degreeCourse = degreeCoursePort
            .findById(Objects.requireNonNull(student.getDegreeCourseId(), "Degree course ID cannot be null"))
            .orElse(null);
        return mapper.toResponse(student, accounts.requireById(student.getId()), degreeCourse, assembler.plain(student.getStudyPlan()),
            careers.view(student, student), careers.adminActions(student));

    }

    @Override
    protected String entityName() {
        return "Student";
    }


}