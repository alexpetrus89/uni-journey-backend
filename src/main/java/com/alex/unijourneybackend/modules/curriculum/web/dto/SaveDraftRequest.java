package com.alex.unijourneybackend.modules.curriculum.web.dto;

import java.util.List;
import java.util.UUID;

import com.alex.unijourneybackend.modules.curriculum.domain.model.CurriculumDraft;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** The whole draft, on top of the version the client read. */
public record SaveDraftRequest(
    @NotNull Long version,
    @NotBlank @Size(max = CurriculumDraft.NAME_MAX_LENGTH) String name,
    @Size(max = CurriculumDraft.DESCRIPTION_MAX_LENGTH) String description,
    @NotNull @Size(max = 100) List<@NotNull UUID> courses,
    @NotNull @Size(max = 30) List<@NotNull @Valid Slot> slots
) {

    /** @param options the courses to choose from; none: a free choice */
    public record Slot(
        @NotNull @Min(1) @Max(6) Integer yearOfStudy,
        @NotNull @Min(1) @Max(2) Integer semester,
        @NotNull @Min(1) @Max(60) Integer cfu,
        @NotNull @Size(max = 100) List<@NotNull UUID> options
    ) {}
}
