package com.alex.unijourneybackend.modules.professor.web.dto.request;

import com.alex.unijourneybackend.modules.user.domain.model.User;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateProfessorInvitationRequest(
    @NotBlank(message = "Email is mandatory")
    @Email(message = "Email must be a valid address")
    @Size(max = User.USERNAME_MAX_LENGTH, message = "Email must be at most {max} characters")
    String email
) {}
