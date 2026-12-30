package com.alex.unijourneybackend.modules.curriculum.application.port.out;

import java.util.List;

import com.alex.unijourneybackend.modules.curriculum.domain.model.Curriculum;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;

public interface CurriculumRepositoryPort {

    /** The curricula of a degree course in their order, the first being the one of who chooses none. */
    List<Curriculum> findByDegreeCourse(DegreeCourseId degreeCourse);
}
