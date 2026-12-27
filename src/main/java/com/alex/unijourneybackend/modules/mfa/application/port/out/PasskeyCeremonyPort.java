package com.alex.unijourneybackend.modules.mfa.application.port.out;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.alex.unijourneybackend.modules.mfa.domain.model.Passkey;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/**
 * The two WebAuthn ceremonies, registration and authentication. The browser gets the options and
 * gives back the authenticator's answer, both as the JSON defined by WebAuthn Level 3; the challenge
 * (random, Base64url) ties the answer to the options.
 */
public interface PasskeyCeremonyPort {

    /** Who registers a passkey: the id is written in the authenticator, the username is shown there. */
    record Holder(UserId accountId, String username, String displayName) {}

    String newChallenge();

    /** @param registered the holder's passkeys: their authenticators refuse to register again */
    String creationOptions(Holder holder, List<Passkey> registered, String challenge);

    /** The passkey just created; empty if the answer is not valid. */
    Optional<Passkey> register(Holder holder, String challenge, String answer, String label, Instant now);

    String requestOptions(Holder holder, List<Passkey> registered, String challenge);

    /** The passkey that signed, with its new counter; empty if the signature is not valid or not of one of these. */
    Optional<Passkey> verify(Holder holder, List<Passkey> registered, String challenge, String answer, Instant now);
}
