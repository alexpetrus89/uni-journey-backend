package com.alex.unijourneybackend.modules.study_plan.domain.valueobject;

import java.util.UUID;

import com.alex.unijourneybackend.common.validation.guard.Guard;


public record StudyPlanId(UUID id) {
    public StudyPlanId { Guard.notNull(id, "id must not be null"); }
    public static StudyPlanId newId() { return new StudyPlanId(UUID.randomUUID()); }
    public StudyPlanId(String id) { this(UUID.fromString(id)); }
    public UUID getId() { return id; }
    @Override public String toString() { return id.toString(); }


}

