package com.alex.unijourneybackend.modules.registration.application.port.out;

import java.time.Instant;
import java.util.Optional;

import com.alex.unijourneybackend.modules.registration.domain.model.PendingRegistration;

public interface PendingRegistrationRepositoryPort {

    void save(PendingRegistration registration);

    Optional<PendingRegistration> findByTokenHash(String tokenHash);

    /** SELECT ... FOR UPDATE: two clicks on the same link activate it once. */
    Optional<PendingRegistration> findByTokenHashForUpdate(String tokenHash);

    /** Every pending request for this e-mail (once one is activated the others are useless). */
    int deleteByUsername(String username);

    int deleteExpired(Instant now);
}
