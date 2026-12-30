package com.alex.unijourneybackend.modules.curriculum.web.dto;

import java.util.UUID;

import com.alex.unijourneybackend.modules.curriculum.domain.model.CurriculumDraft;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** @param copyOf the curriculum to start from, null to start from nothing */
public record CreateDraftRequest(
    @NotBlank String degreeCourse,
    @NotBlank @Size(max = CurriculumDraft.NAME_MAX_LENGTH) String name,
    @Size(max = CurriculumDraft.DESCRIPTION_MAX_LENGTH) String description,
    UUID copyOf
) {}
