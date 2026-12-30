package com.alex.unijourneybackend.modules.professor_duty.application.readmodel;

import com.alex.unijourneybackend.modules.degree_course.domain.enums.DegreeType;
import com.alex.unijourneybackend.modules.professor_duty.domain.model.Duty;

/** A duty of the signed-in professor. */
public record MyDutyView(Duty duty, String degreeCourseId, String degreeCourse, DegreeType graduationClass) {}
