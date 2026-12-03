package com.alex.unijourneybackend.modules.password.web.dto;

import jakarta.validation.constraints.NotBlank;
import com.alex.unijourneybackend.modules.password_policy.application.validation.ValidPassword;

public record ResetPasswordRequest(

    @NotBlank(message = "Token is mandatory")
    String token,

    @NotBlank(message = "Password is mandatory")
    @ValidPassword
    String password

) {}
