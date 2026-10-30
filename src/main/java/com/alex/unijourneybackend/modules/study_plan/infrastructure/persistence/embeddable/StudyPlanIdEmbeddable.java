package com.alex.unijourneybackend.modules.study_plan.infrastructure.persistence.embeddable;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Embeddable;

@Embeddable
public record StudyPlanIdEmbeddable(UUID id) implements Serializable {
    public StudyPlanIdEmbeddable { Objects.requireNonNull(id, "id must not be null"); }
}


