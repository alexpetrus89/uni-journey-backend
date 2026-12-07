package com.alex.unijourneybackend.modules.audit.application.readmodel;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** One audit record as administrators see it. */
public record AuditEntryView(
    UUID id,
    Instant occurredAt,
    String actor,
    String actorRole,
    String action,
    String targetType,
    String targetId,
    String outcome,
    String errorCode,
    String clientIp,
    Map<String, String> details
) {

    public AuditEntryView {
        details = details == null ? Map.of() : Map.copyOf(details);
    }
}
