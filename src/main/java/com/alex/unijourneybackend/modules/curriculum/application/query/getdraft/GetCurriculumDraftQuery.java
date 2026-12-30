package com.alex.unijourneybackend.modules.curriculum.application.query.getdraft;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.curriculum.application.readmodel.CurriculumDraftView;
import com.alex.unijourneybackend.modules.curriculum.domain.model.CurriculumId;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** A draft with the state of every rule. */
public record GetCurriculumDraftQuery(@NotBlank String username, @NotNull CurriculumId id) implements Query<CurriculumDraftView> {}
