package com.alex.unijourneybackend.modules.examination_outcome.web.dto;

import com.alex.unijourneybackend.common.domain.grade.GradeScale;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record RecordOutcomeRequest(
    @NotNull Boolean present,
    @Min(0) @Max(GradeScale.EXAM_MAX) int grade,
    boolean withHonors
) {}
