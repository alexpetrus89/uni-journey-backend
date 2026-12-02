package com.alex.unijourneybackend.modules.student.application.command.swap;

import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.student.application.readmodel.StudyPlanView;

public record SwapCourseCommand(
    String username,
    String courseToRemove,
    String degreeCourseOfCourseToRemove,
    String courseToAdd,
    String degreeCourseOfCourseToAdd
) implements Command<StudyPlanView> {}
