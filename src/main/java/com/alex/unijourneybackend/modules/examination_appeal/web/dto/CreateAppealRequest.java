package com.alex.unijourneybackend.modules.examination_appeal.web.dto;

import java.time.LocalDate;

import com.alex.unijourneybackend.modules.examination_appeal.domain.model.ExaminationAppeal;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateAppealRequest(
    @NotBlank(message = "Course id cannot be blank") String courseId,
    String moduleId,   // required for an integrated course: the module examined
    @NotNull(message = "Date cannot be null") @Future(message = "Date must be in the future") LocalDate date,
    @Size(max = ExaminationAppeal.DESCRIPTION_MAX_LENGTH) String description
) {}
