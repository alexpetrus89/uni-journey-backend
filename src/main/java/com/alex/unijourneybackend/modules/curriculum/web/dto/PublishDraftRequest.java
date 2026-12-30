package com.alex.unijourneybackend.modules.curriculum.web.dto;

import jakarta.validation.constraints.NotNull;

/** The version the professor is looking at. */
public record PublishDraftRequest(@NotNull Long version) {}
