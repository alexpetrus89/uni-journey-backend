package com.alex.unijourneybackend.modules.registration.application.command.request;

import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.registration.domain.model.RegistrationData;

import jakarta.validation.constraints.NotNull;

/**
 * {@code POST /api/v1/registration}: a person asks to register. The answer never depends on what
 * is already registered; the outcome goes by e-mail.
 */
public record RequestRegistrationCommand(@NotNull RegistrationData data) implements Command<Void> {}
