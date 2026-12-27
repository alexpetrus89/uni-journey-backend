package com.alex.unijourneybackend.modules.mfa.application.api;

import java.util.Optional;

import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** Which accounts have a second factor. Read from the database each time: a reset applies at once. */
public interface SecondFactors {

    boolean enrolled(UserId accountId);

    boolean enrolled(String username);

    /** What the holder sees of the second factor; empty if none is enrolled. */
    Optional<SecondFactorView> describe(String username);
}
