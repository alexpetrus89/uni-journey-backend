package com.alex.unijourneybackend.modules.examination_outcome.web.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record RecordOutcomeRequest(
    @NotNull Boolean present,
    @Min(0) @Max(30) int grade,
    boolean withHonors
) {}
