package com.alex.unijourneybackend.modules.mfa.application.api;

import java.time.Instant;

/** The second factor of an account, without secrets. */
public record SecondFactorView(Instant totpEnabledAt, int recoveryCodesLeft) {}
