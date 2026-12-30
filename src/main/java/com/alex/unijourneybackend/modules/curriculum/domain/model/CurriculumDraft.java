package com.alex.unijourneybackend.modules.curriculum.domain.model;

import java.time.Instant;
import java.util.Objects;

import com.alex.unijourneybackend.common.domain.guard.Guard;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;

/**
 * A curriculum being written, or a published one being changed (same id). It may be saved incomplete.
 *
 * @param version grows at every save: who saves on top of an older one is refused, so that two professors do not
 *     cancel each other's work
 */
public record CurriculumDraft(
    CurriculumId id,
    DegreeCourseId degreeCourseId,
    String name,
    String description,
    Composition composition,
    long version,
    Instant updatedAt
) {

    public static final int NAME_MAX_LENGTH = 100;
    public static final int DESCRIPTION_MAX_LENGTH = 500;

    public CurriculumDraft {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(degreeCourseId, "degreeCourseId must not be null");
        Objects.requireNonNull(composition, "composition must not be null");
        Objects.requireNonNull(updatedAt, "updatedAt must not be null");
        Guard.hasText(name, "curriculum name must not be blank");
        name = name.trim();
        Guard.isTrue(name.length() <= NAME_MAX_LENGTH, "curriculum name must be at most " + NAME_MAX_LENGTH + " characters");
        description = description == null || description.isBlank() ? null : description.trim();
        Guard.isTrue(description == null || description.length() <= DESCRIPTION_MAX_LENGTH,
            "curriculum description must be at most " + DESCRIPTION_MAX_LENGTH + " characters");
    }

    public Curriculum toCurriculum() {
        return new Curriculum(degreeCourseId, name, description, composition.courses(), composition.slots());
    }
}
