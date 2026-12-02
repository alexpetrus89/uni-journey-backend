package com.alex.unijourneybackend.modules.user.application.readmodel;

public record DeletionResult(
    String id,
    String username,
    String role,
    String message,
    String referenceCode
) {}
