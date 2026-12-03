package com.alex.unijourneybackend.modules.student.application.command.addprofile;

import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.user.application.readmodel.AccountRolesView;

import jakarta.validation.constraints.NotBlank;

/** The logged-in account becomes a student ({@code POST /api/v1/me/profiles/student}). */
public record AddMyStudentProfileCommand(
    @NotBlank
    String username,

    @NotBlank(message = "Degree course is required")
    String degreeCourseName,

    @NotBlank(message = "ordering is required")
    String ordering
) implements Command<AccountRolesView> {}
