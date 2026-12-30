package com.alex.unijourneybackend.modules.curriculum.application.command.savedraft;

import java.util.List;

import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.curriculum.application.readmodel.CurriculumDraftView;
import com.alex.unijourneybackend.modules.curriculum.domain.model.Curriculum.ElectiveSlot;
import com.alex.unijourneybackend.modules.curriculum.domain.model.CurriculumId;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Saves a draft, at every change: not audited, the publication is. */
public record SaveCurriculumDraftCommand(
    @NotBlank String username,
    @NotNull CurriculumId id,
    long version,
    @NotBlank String name,
    String description,
    @NotNull List<CourseId> courses,
    @NotNull List<ElectiveSlot> slots
) implements Command<CurriculumDraftView> {}
