package com.alex.unijourneybackend.modules.audit.application.readmodel;

import java.time.Instant;

/**
 * Search filters, all optional and combined with AND. {@code actor} and {@code target} match a
 * part of the value (case-insensitive); {@code action} and {@code outcome} match exactly.
 */
public record AuditSearch(
    String actor,
    String action,
    String targetType,
    String targetId,
    String outcome,
    Instant from,
    Instant to
) {

    public static AuditSearch none() {
        return new AuditSearch(null, null, null, null, null, null, null);
    }
}
