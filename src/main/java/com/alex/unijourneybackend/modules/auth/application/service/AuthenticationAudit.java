package com.alex.unijourneybackend.modules.auth.application.service;

import java.time.Clock;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.audit.AuditOutcome;
import com.alex.unijourneybackend.common.application.audit.AuditRecord;
import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.AuditTrail;

/**
 * Sign-in events for the audit trail: they don't go through the command bus. A failed write is
 * logged and never blocks a sign-in.
 */
@Service
public class AuthenticationAudit {

    private static final Logger log = LoggerFactory.getLogger(AuthenticationAudit.class);

    private final AuditTrail trail;
    private final Clock clock;

    @Autowired
    public AuthenticationAudit(AuditTrail trail) {
        this(trail, Clock.systemUTC());
    }

    AuthenticationAudit(AuditTrail trail, Clock clock) {
        this.trail = trail;
        this.clock = clock;
    }

    /** Password sign-in (method {@code password}) or OAuth2 ({@code google}, {@code github}). */
    public void signedIn(String username, String method, String clientIp) {
        write(username, null, "SIGN_IN", username, AuditOutcome.SUCCESS, null, clientIp, Map.of("method", method));
    }

    /** {@code attemptedUsername} is what was typed: it may not be an existing account. */
    public void signInFailed(String attemptedUsername, String errorCode, String clientIp) {
        write(null, null, "SIGN_IN", attemptedUsername, AuditOutcome.FAILURE, errorCode, clientIp, Map.of("method", "password"));
    }

    public void activeRoleChanged(String username, String role, String clientIp) {
        write(username, role, "SWITCH_ACTIVE_ROLE", username, AuditOutcome.SUCCESS, null, clientIp, Map.of());
    }

    private void write(
        String actor,
        String actorRole,
        String action,
        String account,
        AuditOutcome outcome,
        String errorCode,
        String clientIp,
        Map<String, String> details
    ) {
        try {
            trail.append(new AuditRecord(clock.instant(), actor, actorRole, action,
                AuditTarget.of("ACCOUNT", account), outcome, errorCode, clientIp, details));
        } catch (RuntimeException ex) {
            log.error("Audit record not written for {}", action, ex);
        }
    }
}
