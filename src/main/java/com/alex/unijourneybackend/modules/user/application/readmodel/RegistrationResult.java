package com.alex.unijourneybackend.modules.user.application.readmodel;

public record RegistrationResult(
    String id,
    String username,
    String role,
    String message,
    String referenceCode
) {}
