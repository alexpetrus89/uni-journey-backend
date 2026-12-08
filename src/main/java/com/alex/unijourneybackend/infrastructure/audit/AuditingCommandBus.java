package com.alex.unijourneybackend.infrastructure.audit;

import java.time.Clock;
import java.util.Locale;
import java.util.Objects;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.alex.unijourneybackend.common.application.audit.AuditOutcome;
import com.alex.unijourneybackend.common.application.audit.AuditRecord;
import com.alex.unijourneybackend.common.application.audit.AuditTrail;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.domain.exception.UniJourneyException;

import jakarta.validation.ConstraintViolationException;

/**
 * {@link CommandBus} decorator that writes every {@link Audited} command to the audit trail, with
 * its outcome: successful and refused attempts alike (a refused unlock is as interesting as a
 * successful one).
 * <p>
 * Who acted comes from the security context, the client IP from the current request (Tomcat
 * resolves it from X-Forwarded-For for trusted proxies). An audit write that fails is logged and
 * does not undo or fail the use case.
 */
public final class AuditingCommandBus implements CommandBus {

    private static final Logger log = LoggerFactory.getLogger(AuditingCommandBus.class);

    private final CommandBus delegate;
    private final AuditTrail trail;
    private final Clock clock;

    public AuditingCommandBus(CommandBus delegate, AuditTrail trail, Clock clock) {
        this.delegate = Objects.requireNonNull(delegate, "delegate must not be null");
        this.trail = Objects.requireNonNull(trail, "trail must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    @Override
    public <R> R dispatch(Command<R> command) {
        if (!(command instanceof Audited audited)) return delegate.dispatch(command);

        try {
            R result = delegate.dispatch(command);
            write(command, audited, AuditOutcome.SUCCESS, null);
            return result;
        } catch (RuntimeException ex) {
            write(command, audited, AuditOutcome.FAILURE, errorOf(ex));
            throw ex;
        }
    }

    private void write(Command<?> command, Audited audited, AuditOutcome outcome, String errorCode) {
        try {
            Authentication actor = signedInUser();
            trail.append(new AuditRecord(
                clock.instant(),
                actor != null ? actor.getName() : null,
                actor != null ? activeRole(actor) : null,
                actionOf(command),
                audited.auditTarget(),
                outcome,
                errorCode,
                clientIp(),
                audited.auditDetails()));
        } catch (RuntimeException ex) {
            log.error("Audit record not written for {}", command.getClass().getSimpleName(), ex);
        }
    }

    /** {@code UnlockAccountCommand} -> {@code UNLOCK_ACCOUNT}. */
    static String actionOf(Command<?> command) {
        String name = command.getClass().getSimpleName();
        if (name.endsWith("Command")) name = name.substring(0, name.length() - "Command".length());
        return name.replaceAll("([a-z0-9])([A-Z])", "$1_$2").toUpperCase(Locale.ROOT);
    }

    static String errorOf(RuntimeException ex) {
        if (ex instanceof UniJourneyException uj && uj.getCode() != null) return uj.getCode().name();
        if (ex instanceof ConstraintViolationException) return "VALIDATION_FAILED";
        return ex.getClass().getSimpleName();
    }

    /** The current authentication if someone is signed in, {@code null} for anonymous calls. */
    private static Authentication signedInUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) return null;
        return auth;
    }

    private static String activeRole(Authentication auth) {
        for (GrantedAuthority granted : auth.getAuthorities()) {
            String authority = granted.getAuthority();
            if (authority != null && authority.startsWith("ROLE_")) return authority.substring("ROLE_".length());
        }
        return null;
    }

    private static String clientIp() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes
            ? attributes.getRequest().getRemoteAddr()
            : null;
    }


}
