package com.alex.unijourneybackend.modules.auth.infrastructure.security.authorization;

import java.io.Serial;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpMethod;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.util.UrlPathHelper;

import com.alex.unijourneybackend.common.domain.exception.ErrorCode;
import com.alex.unijourneybackend.modules.admin.application.api.AdminAccess;
import com.alex.unijourneybackend.modules.admin.application.api.AdminAccessView;
import com.alex.unijourneybackend.modules.admin.domain.model.AdminPermission;
import com.alex.unijourneybackend.modules.auth.infrastructure.security.session.SecondFactorProof;
import com.alex.unijourneybackend.modules.mfa.application.api.SecondFactors;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.infrastructure.security.SecurityUserAdapter;

/**
 * Authorization of the admin area ({@code adminUrls} in paths-by-role-mappings.json): the session
 * must act as ADMIN, and the admin's permissions, read from the database on every request, must
 * cover the panel the URL belongs to. A change of permissions applies at the next request.
 * <p>
 * The session must also have proved the second factor, and the account must still have one. A
 * session without it does not act as ADMIN in the first place ({@code AccountSessionService}): this
 * is the second line of defence, and stops at once a session whose factor was reset.
 * <ul>
 *   <li>the super admin may do everything;</li>
 *   <li>the other admins never act on the super admin's account (a URL holding his id), never
 *       manage admins, the ADMIN profile of an account or the Vault UI;</li>
 *   <li>a URL of the area no rule covers is denied.</li>
 * </ul>
 * Critical actions ({@link #STEP_UPS}) also want a recent proof of the second factor (step-up, RFC
 * 9470): a session left open on a desk, or stolen, is not enough for them. An admin who lacks the
 * permission is refused as usual, without being asked for a code.
 */
@Component
public class AdminAreaAuthorizationManager {

    static final String ROLE_ADMIN = "ROLE_ADMIN";

    /** First match wins: the more specific rules come first. A null permission = super admin only. */
    static final List<Rule> RULES = List.of(
        Rule.superAdminOnly(null, "/api/v1/admins"),
        Rule.superAdminOnly(null, "/api/v1/admins/**"),
        Rule.superAdminOnly(null, "/api/v1/system/vault/authorize"),

        Rule.of(HttpMethod.POST, "/api/v1/students", AdminPermission.ACCOUNT_CREATION),
        Rule.of(HttpMethod.POST, "/api/v1/professors", AdminPermission.ACCOUNT_CREATION),
        Rule.of(HttpMethod.POST, "/api/v1/professors/invitations", AdminPermission.ACCOUNT_CREATION),

        Rule.of(null, "/api/v1/students/**", AdminPermission.STUDENTS),
        Rule.of(null, "/api/v1/professors/**", AdminPermission.PROFESSORS),
        Rule.of(null, "/api/v1/professor-duties/**", AdminPermission.PROFESSORS),
        Rule.of(null, "/api/v1/courses/**", AdminPermission.PROFESSORS),
        Rule.of(null, "/api/v1/prerequisites/**", AdminPermission.PREREQUISITES),
        Rule.of(null, "/api/v1/institution-settings/**", AdminPermission.INSTITUTION),
        Rule.of(null, "/api/v1/regulations/**", AdminPermission.REGULATIONS),
        Rule.of(null, "/api/v1/accounts/**", AdminPermission.ACCOUNTS),
        Rule.of(null, "/api/v1/auth/blocked-ips/**", AdminPermission.BLOCKED_IPS),
        Rule.of(null, "/api/v1/audit-events/**", AdminPermission.AUDIT_LOG),
        Rule.of(HttpMethod.GET, "/api/v1/system/observability/authorize", AdminPermission.MONITORING),
        Rule.of(HttpMethod.GET, "/api/v1/system/websocket", AdminPermission.MESSAGE_BROKER),
        Rule.of(HttpMethod.POST, "/api/v1/system/restart", AdminPermission.SERVER),
        Rule.of(HttpMethod.POST, "/api/v1/system/shutdown", AdminPermission.SERVER)
    );

    /** How recent the second factor must be; the actions not listed only need the session's proof. */
    static final List<StepUp> STEP_UPS = List.of(
        new StepUp(HttpMethod.POST, "/api/v1/system/restart", SecondFactorProof.CRITICAL_ACTION),
        new StepUp(HttpMethod.POST, "/api/v1/system/shutdown", SecondFactorProof.CRITICAL_ACTION),
        new StepUp(HttpMethod.POST, "/api/v1/admins", SecondFactorProof.CRITICAL_ACTION),
        new StepUp(HttpMethod.PUT, "/api/v1/admins/**", SecondFactorProof.CRITICAL_ACTION),
        new StepUp(HttpMethod.DELETE, "/api/v1/admins/**", SecondFactorProof.CRITICAL_ACTION),
        new StepUp(null, "/api/v1/system/vault/authorize", SecondFactorProof.VAULT)
    );

    /** Adding or removing the ADMIN profile of an account: the super admin's, like creating an admin. */
    private static final String ADMIN_PROFILE = "/api/v1/accounts/*/profiles/*";

    private static final AntPathMatcher MATCHER = new AntPathMatcher();

    private final AdminAccess access;
    private final SecondFactors secondFactors;
    private final Clock clock;

    public AdminAreaAuthorizationManager(AdminAccess access, SecondFactors secondFactors, Clock clock) {
        this.access = access;
        this.secondFactors = secondFactors;
        this.clock = clock;
    }

    /** Used as {@code .access((authentication, context) -> adminArea.decide(authentication, context))}. */
    public AuthorizationDecision decide(Supplier<? extends @Nullable Authentication> authentication, RequestAuthorizationContext context) {
        Authentication auth = authentication.get();
        String method = context.getRequest().getMethod();
        String path = UrlPathHelper.defaultInstance.getPathWithinApplication(context.getRequest());
        if (auth != null && auth.isAuthenticated() && holdsAdmin(auth) && !secondFactorProved(auth))
            return new SecondFactorDecision(ErrorCode.SECOND_FACTOR_REQUIRED);
        if (!isGranted(auth, method, path)) return new AuthorizationDecision(false);
        boolean recent = maxProofAge(method, path)
            .map(maxAge -> SecondFactorProof.provedWithin(auth.getAuthorities(), clock.instant(), maxAge))
            .orElse(true);
        return recent ? new AuthorizationDecision(true) : new SecondFactorDecision(ErrorCode.SECOND_FACTOR_STEP_UP);
    }

    boolean isGranted(@Nullable Authentication auth, String method, String path) {
        if (auth == null || !auth.isAuthenticated() || !actsAsAdmin(auth)) return false;
        Optional<AdminAccessView> admin = access.forUsername(auth.getName());
        return admin.isPresent() && allows(admin.get(), method, path);
    }

    private boolean secondFactorProved(Authentication auth) {
        return SecondFactorProof.proved(auth.getAuthorities(), clock.instant()) && secondFactors.enrolled(auth.getName());
    }

    /** An account with the ADMIN role, active or not: the answer to a missing second factor names it. */
    private static boolean holdsAdmin(Authentication auth) {
        return actsAsAdmin(auth)
            || auth.getPrincipal() instanceof SecurityUserAdapter principal
                && principal.getActiveRole().isEmpty() && principal.hasRole(RoleType.ADMIN);
    }

    /** Refused for want of the second factor, missing or not recent: the 403 carries this code instead of ACCESS_DENIED. */
    public static final class SecondFactorDecision extends AuthorizationDecision {
        @Serial
        private static final long serialVersionUID = 1L;

        private final ErrorCode code;

        SecondFactorDecision(ErrorCode code) {
            super(false);
            this.code = code;
        }

        public ErrorCode code() { return code; }
    }

    static Optional<Duration> maxProofAge(String method, String path) {
        if (isAdminProfile(path)) return Optional.of(SecondFactorProof.CRITICAL_ACTION);
        return STEP_UPS.stream().filter(stepUp -> stepUp.matches(method, path)).findFirst().map(StepUp::maxAge);
    }

    private static boolean isAdminProfile(String path) {
        return MATCHER.match(ADMIN_PROFILE, path) && path.substring(path.lastIndexOf('/') + 1).equalsIgnoreCase("ADMIN");
    }

    static boolean allows(AdminAccessView admin, String method, String path) {
        if (admin.superAdmin()) return true;
        if (admin.superAdminAccountId() != null && path.toLowerCase(Locale.ROOT).contains(admin.superAdminAccountId().toLowerCase(Locale.ROOT)))
            return false;
        if (isAdminProfile(path)) return false;
        return RULES
            .stream()
            .filter(rule -> rule.matches(method, path))
            .findFirst()
            .map(rule -> rule.permission() != null && admin.can(rule.permission()))
            .orElse(false);
    }

    private static boolean actsAsAdmin(Authentication auth) {
        for (GrantedAuthority authority : auth.getAuthorities())
            if (ROLE_ADMIN.equals(authority.getAuthority())) return true;
        return false;
    }

    /** An action and how old the proof of the second factor may be. */
    record StepUp(@Nullable HttpMethod method, String pattern, Duration maxAge) {

        boolean matches(String requestMethod, String path) {
            return (method == null || method.matches(requestMethod)) && MATCHER.match(pattern, path);
        }
    }

    /** A URL of the admin area and the permission it needs ({@code null}: the super admin's only). */
    record Rule(@Nullable HttpMethod method, String pattern, @Nullable AdminPermission permission) {

        static Rule of(@Nullable HttpMethod method, String pattern, AdminPermission permission) {
            return new Rule(method, pattern, permission);
        }

        static Rule superAdminOnly(@Nullable HttpMethod method, String pattern) {
            return new Rule(method, pattern, null);
        }

        boolean matches(String requestMethod, String path) {
            return (method == null || method.matches(requestMethod)) && MATCHER.match(pattern, path);
        }
    }


}
