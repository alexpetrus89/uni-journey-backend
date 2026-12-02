package com.alex.unijourneybackend.modules.study_plan.application.command.swap;

import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.study_plan.application.readmodel.StudyPlanView;

public record SwapCourseCommand(
    String username,
    String courseToRemove,
    String degreeCourseOfCourseToRemove,
    String courseToAdd,
    String degreeCourseOfCourseToAdd
) implements Command<StudyPlanView> {}
