package com.alex.unijourneybackend.common.application.audit;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;

/**
 * One entry of the audit trail.
 *
 * @param actor     username of who acted; {@code null} for the system or an anonymous caller
 * @param actorRole the role the session acted with ({@code ADMIN}, ...), when signed in
 * @param action    upper snake case verb + object, e.g. {@code UNLOCK_ACCOUNT}, {@code SIGN_IN}
 * @param errorCode the {@code ErrorCode} (or exception) when the outcome is FAILURE
 */
public record AuditRecord(
    Instant occurredAt,
    String actor,
    String actorRole,
    String action,
    AuditTarget target,
    AuditOutcome outcome,
    String errorCode,
    String clientIp,
    Map<String, String> details
) {

    public AuditRecord {
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
        Objects.requireNonNull(action, "action must not be null");
        Objects.requireNonNull(outcome, "outcome must not be null");
        details = details == null ? Map.of() : Map.copyOf(details);
    }


}
