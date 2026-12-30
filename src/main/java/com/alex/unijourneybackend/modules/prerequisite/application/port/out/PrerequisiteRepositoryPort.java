package com.alex.unijourneybackend.modules.prerequisite.application.port.out;

import java.util.Collection;
import java.util.Map;
import java.util.Set;

import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;

public interface PrerequisiteRepositoryPort {

    /** The direct prerequisites of these courses; a course without any is absent. */
    Map<CourseId, Set<CourseId>> findByCourses(Collection<CourseId> courses);

    /** The prerequisites of a whole degree course. */
    Map<CourseId, Set<CourseId>> findByDegreeCourse(DegreeCourseId degreeCourse);

    /**
     * Makes the other changes to the prerequisites of the degree course wait for the end of this transaction. Two
     * administrators adding A before B and B before A at the same moment would each see a graph without
     * cycles (write skew): the check is worth something only if one comes after the other.
     */
    void lock(DegreeCourseId degreeCourse);

    void add(DegreeCourseId degreeCourse, CourseId course, CourseId prerequisite);

    /** Nothing happens when it is not there. */
    void remove(CourseId course, CourseId prerequisite);
}
