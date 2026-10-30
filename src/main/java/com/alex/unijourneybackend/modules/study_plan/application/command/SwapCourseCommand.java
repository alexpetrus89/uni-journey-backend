package com.alex.unijourneybackend.modules.study_plan.application.command;

import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.study_plan.web.dto.response.SwapCourseResponse;

public record SwapCourseCommand(
    String username,
    String courseToRemove,
    String degreeCourseOfCourseToRemove,
    String courseToAdd,
    String degreeCourseOfCourseToAdd
) implements Command<SwapCourseResponse> {}
