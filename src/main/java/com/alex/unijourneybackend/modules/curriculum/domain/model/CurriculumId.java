package com.alex.unijourneybackend.modules.curriculum.domain.model;

import java.util.Objects;
import java.util.UUID;

/** Identity of a curriculum: its draft has the same one. */
public record CurriculumId(UUID id) {

    public CurriculumId {
        Objects.requireNonNull(id, "id must not be null");
    }

    public static CurriculumId newId() { return new CurriculumId(UUID.randomUUID()); }

    @Override public String toString() { return id.toString(); }
}
