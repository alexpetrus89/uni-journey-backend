package com.alex.unijourneybackend.modules.prerequisite.application.api;

import java.util.Collection;
import java.util.Map;
import java.util.Set;

import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;

/** What other modules ask about prerequisites. */
public interface CoursePrerequisites {

    /**
     * The direct prerequisites of several courses, with one query.
     * @return by course; a course without prerequisites is absent
     */
    Map<CourseId, Set<CourseId>> of(Collection<CourseId> courses);
}
