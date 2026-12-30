package com.alex.unijourneybackend.modules.student.application.command.chooseelective;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.student.application.readmodel.StudyPlanView;

/**
 * The student fills an elective slot of the study plan, or changes the course in it.
 *
 * @param degreeCourse the degree course of the chosen course; null: the student's own
 */
public record ChooseElectiveCommand(
    @NotBlank String username,
    @NotNull UUID slotId,
    @NotBlank String course,
    String degreeCourse
) implements Command<StudyPlanView> {}
