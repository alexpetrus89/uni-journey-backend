package com.alex.unijourneybackend.modules.mfa.application.api;

import java.time.Instant;

/**
 * A passkey as its holder sees it.
 *
 * @param synced     whether a password manager may copy it to the holder's other devices
 * @param lastUsedAt null if never used after the registration
 */
public record PasskeyView(String id, String label, boolean synced, Instant createdAt, Instant lastUsedAt) {}
