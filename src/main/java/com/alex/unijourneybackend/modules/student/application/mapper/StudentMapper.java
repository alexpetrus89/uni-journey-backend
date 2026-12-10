package com.alex.unijourneybackend.modules.student.application.mapper;

import java.util.Set;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.alex.unijourneybackend.common.application.mapping.UniJourneyMapperConfig;
import com.alex.unijourneybackend.modules.degree_course.domain.model.DegreeCourse;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.student.application.readmodel.CareerAction;
import com.alex.unijourneybackend.modules.student.application.readmodel.CareerView;
import com.alex.unijourneybackend.modules.student.application.readmodel.StudentView;
import com.alex.unijourneybackend.modules.student.application.readmodel.StudyPlanView;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

@Mapper(config = UniJourneyMapperConfig.class)
public interface StudentMapper {

    /** The current career joined with the data of its account; no degree course gives null. */
    @Mapping(target = "id", source = "student.id")
    @Mapping(target = "username", source = "account.username")
    @Mapping(target = "fiscalCode", source = "account.taxCode")
    @Mapping(target = "register", source = "student.register.value")
    @Mapping(target = "degreeCourse", source = "degreeCourse")
    @Mapping(target = "studyPlan", source = "studyPlan")
    @Mapping(target = "career", source = "career")
    @Mapping(target = "actions", source = "actions")
    StudentView toResponse(
        Student student,
        AccountSummary account,
        DegreeCourse degreeCourse,
        StudyPlanView studyPlan,
        CareerView career,
        Set<CareerAction> actions);

    StudentView.DegreeCourse toView(DegreeCourse degreeCourse);

    default String id(UserId id) { return id.toString(); }

    default String id(DegreeCourseId id) { return id.toString(); }
}
