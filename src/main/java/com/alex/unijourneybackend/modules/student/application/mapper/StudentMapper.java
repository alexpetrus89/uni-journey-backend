package com.alex.unijourneybackend.modules.student.application.mapper;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.degree_course.domain.model.DegreeCourse;
import com.alex.unijourneybackend.modules.student.application.readmodel.StudentView;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.study_plan.application.readmodel.StudyPlanView;

@Component
public class StudentMapper {

    public StudentView toResponse(Student student, DegreeCourse degreeCourse, StudyPlanView studyPlan) {
        StudentView.DegreeCourse degreeCourseView = degreeCourse == null ? null : new StudentView.DegreeCourse(
            degreeCourse.getId().toString(),
            degreeCourse.getName(),
            degreeCourse.getGraduationClass().name(),
            degreeCourse.getDuration());
        return new StudentView(
            student.getId().toString(),
            student.getUsername(),
            student.getFirstName(),
            student.getLastName(),
            student.getDob(),
            student.getAge(),
            student.getTaxCode().value(),
            student.getPhoneNumber() == null ? null : student.getPhoneNumber().value(),
            student.getRegister().value(),
            student.getAddress().street(),
            student.getAddress().city(),
            student.getAddress().country(),
            student.getAddress().zipCode(),
            degreeCourseView,
            studyPlan
        );
    }
}
