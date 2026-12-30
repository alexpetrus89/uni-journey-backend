package com.alex.unijourneybackend.modules.degree_change.web.dto;

import com.alex.unijourneybackend.modules.degree_change.domain.model.DegreeChangeRequest;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RejectionRequest(@NotBlank @Size(max = DegreeChangeRequest.TEXT_MAX_LENGTH) String reasons) {}
