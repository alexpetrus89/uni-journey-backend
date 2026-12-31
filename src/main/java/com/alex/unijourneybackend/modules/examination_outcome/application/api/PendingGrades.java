package com.alex.unijourneybackend.modules.examination_outcome.application.api;

import java.util.Set;

import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

/** The passing grades a student has neither accepted nor refused yet. */
public interface PendingGrades {

    boolean existFor(Register register);

    /** Those of the student whose course, or a module of it, is one of these. */
    boolean existFor(Register register, Set<CourseId> courses);
}
