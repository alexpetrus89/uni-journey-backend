package com.alex.unijourneybackend.modules.curriculum.application.query.getdesk;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.curriculum.application.readmodel.CurriculumDeskView;

import jakarta.validation.constraints.NotBlank;

/** The courses, the curricula and the drafts of a degree course, for the professor who looks after them. */
public record GetCurriculumDeskQuery(@NotBlank String username, @NotBlank String degreeCourse) implements Query<CurriculumDeskView> {}
