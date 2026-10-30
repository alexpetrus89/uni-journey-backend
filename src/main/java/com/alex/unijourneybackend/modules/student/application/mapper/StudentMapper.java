package com.alex.unijourneybackend.modules.student.application.mapper;


import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.degree_course.domain.model.DegreeCourse;
import com.alex.unijourneybackend.modules.degree_course.web.dto.DegreeCourseDto;
import com.alex.unijourneybackend.modules.degree_course.web.mapper.DegreeCourseMapper;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.web.dto.response.StudentResponse;
import com.alex.unijourneybackend.modules.study_plan.web.dto.response.StudyPlanResponse;


@Component
public class StudentMapper {

    public StudentResponse toResponse(Student student, DegreeCourse degreeCourse, StudyPlanResponse studyPlan) {
        DegreeCourseDto degreeCourseDto = degreeCourse != null ? DegreeCourseMapper.toDto(degreeCourse) : null;

        return new StudentResponse(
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
            degreeCourseDto,
            studyPlan
        );
    }


}
