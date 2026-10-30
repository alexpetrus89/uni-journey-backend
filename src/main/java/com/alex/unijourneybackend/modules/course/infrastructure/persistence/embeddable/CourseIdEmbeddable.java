package com.alex.unijourneybackend.modules.course.infrastructure.persistence.embeddable;


import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Embeddable;

@Embeddable
public record CourseIdEmbeddable(UUID id) implements Serializable {
    public CourseIdEmbeddable { Objects.requireNonNull(id, "id must not be null"); }
}

