package com.alex.unijourneybackend.modules.mfa.application.api;

import java.time.Instant;
import java.util.List;

/**
 * The second factor of an account, without secrets.
 *
 * @param totpEnabledAt null if there is no authenticator app
 */
public record SecondFactorView(Instant totpEnabledAt, int recoveryCodesLeft, List<PasskeyView> passkeys) {}
