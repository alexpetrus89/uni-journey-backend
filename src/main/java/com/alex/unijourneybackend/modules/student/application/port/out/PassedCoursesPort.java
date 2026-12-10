package com.alex.unijourneybackend.modules.student.application.port.out;

import java.util.Set;

import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

/**
 * Courses a career has passed (registered in its booklet), as the careers need them to award the
 * degree. Implemented by the booklet module, which depends on students: students never depend on
 * the booklet.
 */
public interface PassedCoursesPort {

    /** The courses registered in the booklet of the career with this register. */
    Set<CourseId> passedCourseIds(Register register);
}
