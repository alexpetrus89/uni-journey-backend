package com.alex.unijourneybackend.modules.student.application.query.getstudents;

import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.student.application.mapper.StudentMapper;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.application.readmodel.CareerViewAssembler;
import com.alex.unijourneybackend.modules.student.application.readmodel.StudentView;
import com.alex.unijourneybackend.modules.student.application.readmodel.StudyPlanViewAssembler;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** Student profiles, each joined with its account (loaded in one query per page). */
@Component
public class GetStudentsHandler implements QueryHandler<GetStudentsQuery, PageResult<StudentView>> {

    private final StudentRepositoryPort port;
    private final DegreeCourseRepositoryPort degreeCoursePort;
    private final AccountDirectory accounts;
    private final StudyPlanViewAssembler assembler;
    private final StudentMapper mapper;
    private final CareerViewAssembler careers;

    public GetStudentsHandler(
        StudentRepositoryPort port,
        DegreeCourseRepositoryPort degreeCoursePort,
        AccountDirectory accounts,
        StudyPlanViewAssembler assembler,
        StudentMapper mapper,
        CareerViewAssembler careers
    ) {
        this.port = port;
        this.degreeCoursePort = degreeCoursePort;
        this.accounts = accounts;
        this.assembler = assembler;
        this.mapper = mapper;
        this.careers = careers;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<StudentView> handle(GetStudentsQuery query) {
        PageResult<Student> page = port.findAll(Objects.requireNonNull(query.pageQuery(), "pageQuery cannot be null"));
        Map<UserId, AccountSummary> byId = accounts.findAllById(page.content().stream().map(student -> Objects.requireNonNull(student).getId()).toList());
        return page.map(student -> mapper.toResponse(
            student,
            Objects.requireNonNull(byId.get(student.getId()), () -> "Account of student " + student.getId() + " not found"),
            degreeCoursePort.findById(Objects.requireNonNull(student.getDegreeCourseId(), "Degree Course Id cannot be null")).orElse(null),
            assembler.plain(student.getStudyPlan()),
            careers.summary(student),
            careers.adminActions(student)));
    }


}
