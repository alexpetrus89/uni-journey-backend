package com.alex.unijourneybackend.modules.curriculum.application.api;

import java.util.Optional;

import com.alex.unijourneybackend.modules.curriculum.domain.model.Curriculum;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;

/** What other modules ask about curricula. */
public interface CurriculumCatalog {

    /**
     * The curriculum a student enrolls with.
     *
     * @param name the chosen one. Null or blank means the first of the degree course: a request made before curricula
     *     existed (a registration waiting for its e-mail, a page still open during an update) does not say it
     * @return empty when the degree course offers no curricula
     * @throws java.util.NoSuchElementException when the degree course has no curriculum of that name, or withdrew it days ago
     */
    Optional<Curriculum> choose(DegreeCourseId degreeCourse, String name);
}
