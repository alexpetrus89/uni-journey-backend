package com.alex.unijourneybackend.modules.student.application.factory;

import java.util.Set;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.student.domain.model.StudyPlan;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

@Service
public class StudentFactory {

    /** New student profile of an account, with the initial study plan of its degree course. */
    public Student create(
        UserId accountId,
        DegreeCourseId degreeCourseId,
        Set<CourseId> initialCourseIds,
        Register register,
        String ordering
    ) {
        return new Student(accountId, register, degreeCourseId, new StudyPlan(ordering, initialCourseIds));
    }


}
