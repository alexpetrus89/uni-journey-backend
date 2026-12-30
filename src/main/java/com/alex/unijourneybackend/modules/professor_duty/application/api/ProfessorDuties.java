package com.alex.unijourneybackend.modules.professor_duty.application.api;

import java.util.List;

import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.professor_duty.domain.exception.DutyNotEntrustedException;
import com.alex.unijourneybackend.modules.professor_duty.domain.model.Duty;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/**
 * Who holds which duty now: read from the database at every question, so that a duty taken away stops at the next
 * request. A professor whose profile was removed holds none.
 */
public interface ProfessorDuties {

    boolean isEntrusted(String username, Duty duty, DegreeCourseId degreeCourse);

    /** The degree courses for which this professor holds the duty, by name. */
    List<DegreeCourseId> degreeCoursesOf(String username, Duty duty);

    /** The accounts of the professors who hold the duty for this degree course. */
    List<UserId> professorsOf(Duty duty, DegreeCourseId degreeCourse);

    /** @throws DutyNotEntrustedException 403, if the professor does not hold the duty for this degree course */
    default void require(String username, Duty duty, DegreeCourseId degreeCourse) {
        if (!isEntrusted(username, duty, degreeCourse))
            throw new DutyNotEntrustedException("'%s' does not hold the duty %s for the degree course '%s'.".formatted(username, duty, degreeCourse));
    }
}
