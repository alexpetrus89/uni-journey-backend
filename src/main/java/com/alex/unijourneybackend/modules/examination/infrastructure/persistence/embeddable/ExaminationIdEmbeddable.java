package com.alex.unijourneybackend.modules.examination.infrastructure.persistence.embeddable;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Embeddable;

@Embeddable
public record ExaminationIdEmbeddable(UUID id) implements Serializable {
    public ExaminationIdEmbeddable { Objects.requireNonNull(id, "id must not be null"); }
}
