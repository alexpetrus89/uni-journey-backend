package com.alex.unijourneybackend.modules.mfa.domain.model;

import java.time.Instant;
import java.util.Objects;

/**
 * A passkey registered by the holder. Only its public half is here: the private key stays in the
 * authenticator, which signs a random challenge at every use.
 *
 * @param id                the credential id, Base64url
 * @param label             the name given by the holder, to tell the devices apart
 * @param attestationObject what the authenticator sent at registration, public key included, Base64url
 * @param transports        how the browser reaches it (internal, hybrid, usb...), comma separated
 * @param signatureCount    the authenticator's counter at the last use; 0 if it has none
 * @param synced            whether a password manager may copy it to the holder's other devices
 * @param lastUsedAt        null if never used after the registration
 */
public record Passkey(
    String id,
    String label,
    String attestationObject,
    String transports,
    long signatureCount,
    boolean synced,
    Instant createdAt,
    Instant lastUsedAt
) {
    public static final int MAX_LABEL = 60;

    public Passkey {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(label, "label must not be null");
        Objects.requireNonNull(attestationObject, "attestationObject must not be null");
        Objects.requireNonNull(createdAt, "createdAt must not be null");
    }

    public Passkey usedAt(Instant when, long newSignatureCount) {
        return new Passkey(id, label, attestationObject, transports, newSignatureCount, synced, createdAt, when);
    }
}
