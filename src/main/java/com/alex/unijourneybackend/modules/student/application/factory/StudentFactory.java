package com.alex.unijourneybackend.modules.student.application.factory;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Objects;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.student.domain.model.StudyPlan;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

@Service
public class StudentFactory {

    private final Clock clock;

    public StudentFactory(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    /** New career of an account, enrolled today, with its initial study plan. */
    public Student create(
        UserId accountId,
        DegreeCourseId degreeCourseId,
        StudyPlan initialPlan,
        Register register
    ) {
        return new Student(accountId, register, degreeCourseId, initialPlan, LocalDate.now(clock));
    }


}
