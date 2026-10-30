package com.alex.unijourneybackend.modules.degree_course.infrastructure.persistence.embeddable;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Embeddable;

@Embeddable
public record DegreeCourseIdEmbeddable(UUID id) implements Serializable {
    public DegreeCourseIdEmbeddable { Objects.requireNonNull(id, "id must not be null"); }
}

