package com.alex.unijourneybackend.common.application.audit;

import java.util.Map;

/**
 * A command whose execution is written to the audit trail by the command bus: who (the signed-in
 * user, or nobody for public flows), what (the action, derived from the command's name: {@code
 * UnlockAccountCommand} becomes {@code UNLOCK_ACCOUNT}), on what ({@link #auditTarget()}), when,
 * from which IP, and whether it succeeded (with the error code when it didn't).
 * <p>
 * The command itself is never stored: it may carry passwords or personal data.
 */
public interface Audited {

    AuditTarget auditTarget();

    /** Extra, non-sensitive facts worth keeping (e.g. the role added to an account). */
    default Map<String, String> auditDetails() {
        return Map.of();
    }


}
