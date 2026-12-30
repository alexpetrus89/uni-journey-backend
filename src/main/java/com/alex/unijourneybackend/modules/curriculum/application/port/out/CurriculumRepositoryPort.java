package com.alex.unijourneybackend.modules.curriculum.application.port.out;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.alex.unijourneybackend.modules.curriculum.domain.model.Curriculum;
import com.alex.unijourneybackend.modules.curriculum.domain.model.CurriculumId;
import com.alex.unijourneybackend.modules.curriculum.domain.model.PublishedCurriculum;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;

public interface CurriculumRepositoryPort {

    /**
     * The curricula of a degree course in their order, withdrawn ones included. All from the same instant: a
     * curriculum published meanwhile is seen whole, as it was or as it is.
     */
    List<PublishedCurriculum> findByDegreeCourse(DegreeCourseId degreeCourse);

    Optional<DegreeCourseId> findDegreeCourseOf(CurriculumId id);

    /** Until the transaction ends, no other one publishes or withdraws a curriculum of this degree course. */
    void lock(DegreeCourseId degreeCourse);

    /** Adds it after the others or, when the id exists, replaces description, courses and slots. */
    void publish(CurriculumId id, Curriculum curriculum);

    /** @param withdrawnAt null to offer it again */
    void changeWithdrawal(CurriculumId id, Instant withdrawnAt);
}
