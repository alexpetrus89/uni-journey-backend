package com.alex.unijourneybackend.modules.examination.domain.valueobject;

import java.util.UUID;

import com.alex.unijourneybackend.common.validation.guard.Guard;

public record ExaminationId(UUID id) {

    public ExaminationId { Guard.notNull(id, "id must not be null"); }
    public static ExaminationId newId() { return new ExaminationId(UUID.randomUUID()); }
    public ExaminationId(String id) { this(UUID.fromString(id)); }
    public UUID getId() { return id; }
    @Override public String toString() { return id.toString(); }


}
