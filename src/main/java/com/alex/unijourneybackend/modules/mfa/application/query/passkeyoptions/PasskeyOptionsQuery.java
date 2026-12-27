package com.alex.unijourneybackend.modules.mfa.application.query.passkeyoptions;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.mfa.application.api.PasskeyChallenge;
import com.alex.unijourneybackend.modules.mfa.application.api.PasskeyOptions;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** The first half of a passkey ceremony. A query: the challenge is kept by the caller, nothing is stored here. */
public record PasskeyOptionsQuery(@NotBlank String username, @NotNull PasskeyChallenge.Purpose purpose, boolean proved)
    implements Query<PasskeyOptions> {}
