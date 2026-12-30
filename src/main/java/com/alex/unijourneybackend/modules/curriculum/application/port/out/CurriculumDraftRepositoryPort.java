package com.alex.unijourneybackend.modules.curriculum.application.port.out;

import java.util.List;
import java.util.Optional;

import com.alex.unijourneybackend.common.domain.exception.ConcurrentUpdateException;
import com.alex.unijourneybackend.modules.curriculum.domain.model.CurriculumDraft;
import com.alex.unijourneybackend.modules.curriculum.domain.model.CurriculumId;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;

public interface CurriculumDraftRepositoryPort {

    Optional<CurriculumDraft> findById(CurriculumId id);

    /** By name. */
    List<CurriculumDraft> findByDegreeCourse(DegreeCourseId degreeCourse);

    void add(CurriculumDraft draft);

    /**
     * Saves what changed on top of the version the draft carries.
     * @return the version saved
     * @throws ConcurrentUpdateException if somebody saved after that version, or deleted the draft
     */
    long update(CurriculumDraft draft);

    /** @throws ConcurrentUpdateException if somebody saved it after this version */
    void delete(CurriculumDraft draft);
}
