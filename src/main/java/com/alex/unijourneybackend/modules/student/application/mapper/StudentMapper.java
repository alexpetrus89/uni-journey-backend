package com.alex.unijourneybackend.modules.student.application.mapper;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.degree_course.domain.model.DegreeCourse;
import com.alex.unijourneybackend.modules.student.application.readmodel.StudentView;
import com.alex.unijourneybackend.modules.student.application.readmodel.StudyPlanView;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;

@Component
public class StudentMapper {

    /** The student profile joined with the data of its account. */
    public StudentView toResponse(Student student, AccountSummary account, DegreeCourse degreeCourse, StudyPlanView studyPlan) {
        StudentView.DegreeCourse degreeCourseView = degreeCourse == null ? null : new StudentView.DegreeCourse(
            degreeCourse.getId().toString(),
            degreeCourse.getName(),
            degreeCourse.getGraduationClass().name(),
            degreeCourse.getDuration());
        return new StudentView(
            student.getId().toString(),
            account.username(),
            account.firstName(),
            account.lastName(),
            account.dob(),
            account.age(),
            account.taxCode(),
            account.phone(),
            student.getRegister().value(),
            account.street(),
            account.city(),
            account.country(),
            account.zip(),
            degreeCourseView,
            studyPlan
        );
    }
}
