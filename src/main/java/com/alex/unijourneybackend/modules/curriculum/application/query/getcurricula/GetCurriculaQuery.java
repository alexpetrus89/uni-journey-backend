package com.alex.unijourneybackend.modules.curriculum.application.query.getcurricula;

import java.util.List;

import jakarta.validation.constraints.NotBlank;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.curriculum.application.readmodel.CurriculumView;

/** The curricula of a degree course, for who is about to enroll: public, like the degree courses. */
public record GetCurriculaQuery(@NotBlank String degreeCourse) implements Query<List<CurriculumView>> {}
