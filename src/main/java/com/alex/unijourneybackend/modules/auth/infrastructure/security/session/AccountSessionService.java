package com.alex.unijourneybackend.modules.auth.infrastructure.security.session;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.FactorGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.domain.exception.ErrorCode;
import com.alex.unijourneybackend.common.domain.exception.RoleNotGrantedException;
import com.alex.unijourneybackend.modules.mfa.application.api.SecondFactorException;
import com.alex.unijourneybackend.modules.mfa.application.api.SecondFactors;
import com.alex.unijourneybackend.modules.mfa.domain.model.SecondFactorMethod;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.infrastructure.security.SecurityUserAdapter;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * The account of the current session and its <em>active role</em>.
 * <p>
 * The roles of an account change while it is logged in (a profile added from the account menu or
 * removed by an admin): they are reloaded from the database here, and the authentication stored in
 * the session (Spring Session) is replaced whenever its authorities must change.
 * Works the same for form and OAuth2 logins: both keep the account's username as principal name.
 * <p>
 * The ADMIN role needs a second factor: until the session has proved one (and again after
 * {@link SecondFactorProof#MAX_AGE}) ADMIN is never the active role, so every check of the role
 * refuses it. The proved factors stay in the authentication whatever role is active.
 */
@Service
public class AccountSessionService {

    private static final Logger log = LoggerFactory.getLogger(AccountSessionService.class);

    /** What the client is told about the session: all the roles and the active one ({@code ROLE_...}). */
    public record SessionAccount(String username, List<String> roles, String activeRole, SecondFactorState secondFactor) {

        public Optional<RoleType> active() { return RoleType.parse(activeRole); }
    }

    /** What the ADMIN role needs in this session. */
    public enum SecondFactorState { NOT_NEEDED, SETUP_REQUIRED, REQUIRED, PROVED }

    private final UserDetailsService userDetailsService;
    private final RedisAccountSessionRegistry registry;
    private final SecondFactors secondFactors;
    private final Clock clock;

    public AccountSessionService(
        UserDetailsService userDetailsService,
        RedisAccountSessionRegistry registry,
        SecondFactors secondFactors,
        Clock clock
    ) {
        this.userDetailsService = userDetailsService;
        this.registry = registry;
        this.secondFactors = secondFactors;
        this.clock = clock;
    }

    /**
     * Saves a fresh sign-in in the HTTP session under a new session id (session fixation) and
     * records the session for revocation. A fresh sign-in has proved no second factor: an
     * account that is only ADMIN starts without active role.
     */
    public SessionAccount signIn(Authentication authentication, HttpServletRequest request) {
        SecurityUserAdapter principal = (SecurityUserAdapter) authentication.getPrincipal();
        principal.eraseCredentials();
        principal = withoutUnprovedAdmin(principal, authentication.getAuthorities());
        store(principal, authentication, SecondFactorProof.factorsIn(authentication.getAuthorities()), request, true);
        request.getSession().setAttribute(SessionLifetimeFilter.SIGNED_IN_AT, clock.millis());
        return describe(principal, authentication.getAuthorities());
    }

    private void registerSession(Authentication authentication, HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) registry.register(authentication.getName(), session.getId());
    }

    /** Describes an authentication as it is, without reloading anything (e.g. right after login). */
    public SessionAccount describe(Authentication authentication) {
        if (authentication.getPrincipal() instanceof SecurityUserAdapter principal)
            return describe(principal, authentication.getAuthorities());
        // other principals carry only their authorities
        List<String> roles = RoleType.authoritiesOf(rolesIn(authentication.getAuthorities()));
        return new SessionAccount(authentication.getName(), roles, activeRoleOf(authentication.getAuthorities())
            .map(role -> Objects.requireNonNull(role).authority()).orElse(null), SecondFactorState.NOT_NEEDED);
    }

    private SessionAccount describe(SecurityUserAdapter principal, Collection<? extends GrantedAuthority> proofs) {
        return new SessionAccount(
            principal.getUsername(),
            RoleType.authoritiesOf(principal.getRoles()),
            principal.getActiveRole().map(role -> Objects.requireNonNull(role).authority()).orElse(null),
            secondFactorState(principal, proofs));
    }

    private SecondFactorState secondFactorState(SecurityUserAdapter principal, Collection<? extends GrantedAuthority> proofs) {
        if (!principal.hasRole(RoleType.ADMIN)) return SecondFactorState.NOT_NEEDED;
        if (!secondFactors.enrolled(principal.getUsername())) return SecondFactorState.SETUP_REQUIRED;
        return SecondFactorProof.proved(proofs, clock.instant()) ? SecondFactorState.PROVED : SecondFactorState.REQUIRED;
    }

    /**
     * The session's account with its current roles. The active role is kept while the account
     * still has it; an account left with a single role acts with it. If that changes the
     * authorities, the session's authentication is replaced.
     * <p>
     * Empty, and the session is invalidated, when the account no longer exists (closed, soft
     * deleted) or has been disabled: the session must not outlive the account.
     */
    public Optional<SessionAccount> current(Authentication authentication, HttpServletRequest request) {
        Optional<SecurityUserAdapter> fresh = reload(authentication.getName());
        if (fresh.isEmpty() || !fresh.get().isEnabled()) {
            log.info("Session of {} ended: the account is closed or disabled", authentication.getName());
            SecurityContextHolder.clearContext();
            HttpSession session = request.getSession(false);
            if (session != null) session.invalidate();
            return Optional.empty();
        }
        registerSession(authentication, request);

        Optional<RoleType> active = activeRoleOf(authentication.getAuthorities());
        SecurityUserAdapter principal = withoutUnprovedAdmin(
            active.filter(fresh.get()::hasRole)
                .map(fresh.get()::withActiveRole)
                .orElseGet(() -> fresh.get().getRoles().size() == 1 ? fresh.get() : fresh.get().withActiveRole(null)),
            authentication.getAuthorities());

        if (!sameAuthorities(authentication.getAuthorities(), principal.getAuthorities())) {
            log.info("Roles of {} changed: active role now {}", principal.getUsername(), principal.getActiveRole().orElse(null));
            store(principal, authentication, SecondFactorProof.factorsIn(authentication.getAuthorities()), request, false);
        }
        return Optional.of(describe(principal, authentication.getAuthorities()));
    }

    /**
     * Makes {@code role} the active role of the session.
     *
     * @throws RoleNotGrantedException if the account does not have that role
     * @throws SecondFactorException for ADMIN, if the session has not proved the second factor
     */
    public SessionAccount switchActiveRole(Authentication authentication, RoleType role, HttpServletRequest request) {
        Objects.requireNonNull(role, "role must not be null");
        SecurityUserAdapter fresh = reload(authentication.getName())
            .orElseThrow(() -> new RoleNotGrantedException(role.authority()));

        SecurityUserAdapter principal = fresh.withActiveRole(role);   // RoleNotGrantedException
        if (role == RoleType.ADMIN) requireSecondFactor(principal, authentication);
        store(principal, authentication, SecondFactorProof.factorsIn(authentication.getAuthorities()), request, true);
        log.info("{} now acts as {}", principal.getUsername(), role);
        return describe(principal, authentication.getAuthorities());
    }

    /** Whether the session has proved the second factor and the proof still counts. */
    public boolean secondFactorProved(Authentication authentication) {
        return SecondFactorProof.proved(authentication.getAuthorities(), clock.instant());
    }

    /** Whether the proof is recent enough for a critical action. */
    public boolean secondFactorProvedRecently(Authentication authentication) {
        return SecondFactorProof.provedWithin(authentication.getAuthorities(), clock.instant(), SecondFactorProof.CRITICAL_ACTION);
    }

    /**
     * Records the second factor just proved, under a new session id. An account that is only
     * ADMIN acts as such from now on; one with more roles keeps its active role, or chooses it next.
     */
    public SessionAccount secondFactorProved(Authentication authentication, SecondFactorMethod method, HttpServletRequest request) {
        SecurityUserAdapter fresh = reload(authentication.getName())
            .orElseThrow(() -> new RoleNotGrantedException(RoleType.ADMIN.authority()));
        String proved = SecondFactorProof.authorityOf(method);
        List<FactorGrantedAuthority> factors = new ArrayList<>(SecondFactorProof.factorsIn(authentication.getAuthorities()));
        factors.removeIf(factor -> proved.equals(factor.getAuthority()));
        factors.add(FactorGrantedAuthority.withAuthority(proved).issuedAt(clock.instant()).build());

        SecurityUserAdapter principal = fresh.getRoles().size() == 1
            ? fresh
            : activeRoleOf(authentication.getAuthorities()).filter(fresh::hasRole).map(fresh::withActiveRole).orElse(fresh);
        store(principal, authentication, factors, request, true);
        log.info("{} proved the second factor ({})", principal.getUsername(), method);
        return describe(principal, factors);
    }

    // =========================
    // helpers
    // =========================
    private void requireSecondFactor(SecurityUserAdapter principal, Authentication authentication) {
        SecondFactorState state = secondFactorState(principal, authentication.getAuthorities());
        if (state == SecondFactorState.SETUP_REQUIRED) throw new SecondFactorException(ErrorCode.SECOND_FACTOR_SETUP_REQUIRED);
        if (state != SecondFactorState.PROVED) throw new SecondFactorException(ErrorCode.SECOND_FACTOR_REQUIRED);
    }

    /** ADMIN as active role only with the second factor proved; otherwise no active role. */
    private SecurityUserAdapter withoutUnprovedAdmin(SecurityUserAdapter principal, Collection<? extends GrantedAuthority> proofs) {
        boolean admin = principal.getActiveRole().filter(RoleType.ADMIN::equals).isPresent();
        return admin && secondFactorState(principal, proofs) != SecondFactorState.PROVED ? principal.withActiveRole(null) : principal;
    }

    private Optional<SecurityUserAdapter> reload(String username) {
        try {
            UserDetails details = userDetailsService.loadUserByUsername(username);
            if (!(details instanceof SecurityUserAdapter principal)) return Optional.empty();
            principal.eraseCredentials();   // the session lives in Redis: no password hash there
            return Optional.of(principal);
        } catch (UsernameNotFoundException _) {
            return Optional.empty();
        }
    }

    /**
     * Replaces the authentication in the security context and in the HTTP session (the login
     * controller saves the context explicitly as well). A privilege change gets a new session id.
     */
    private void store(
        SecurityUserAdapter principal,
        Authentication previous,
        List<FactorGrantedAuthority> factors,
        HttpServletRequest request,
        boolean newSessionId
    ) {
        List<GrantedAuthority> authorities = new ArrayList<>(principal.getAuthorities());
        authorities.addAll(factors);
        UsernamePasswordAuthenticationToken token =
            UsernamePasswordAuthenticationToken.authenticated(principal, null, authorities);
        token.setDetails(previous.getDetails());

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(token);
        SecurityContextHolder.setContext(context);

        if (newSessionId && request.getSession(false) != null)
            request.changeSessionId();
        HttpSession session = request.getSession(true);
        session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, context);
        if (newSessionId) registry.register(principal.getUsername(), session.getId());
    }

    /** The active role is the (only) {@code ROLE_} authority of the authentication. */
    public static Optional<RoleType> activeRoleOf(Collection<? extends GrantedAuthority> authorities) {
        Set<RoleType> roles = rolesIn(authorities);
        return roles.size() == 1 ? roles.stream().findFirst() : roles.stream().min(RoleType.BY_PRIORITY);
    }

    private static Set<RoleType> rolesIn(Collection<? extends GrantedAuthority> authorities) {
        Set<RoleType> roles = EnumSet.noneOf(RoleType.class);
        for (GrantedAuthority authority : authorities) {
            String name = authority.getAuthority();
            if (name != null && name.startsWith(RoleType.AUTHORITY_PREFIX))
                RoleType.parse(name).ifPresent(roles::add);
        }
        return roles;
    }

    private static boolean sameAuthorities(Collection<? extends GrantedAuthority> a, Collection<? extends GrantedAuthority> b) {
        return names(a).equals(names(b));
    }

    /** The role's authorities: the proved factors are not part of the account. */
    private static Set<String> names(Collection<? extends GrantedAuthority> authorities) {
        return authorities.stream().filter(granted -> !(granted instanceof FactorGrantedAuthority)).map(granted -> Objects.requireNonNull(granted).getAuthority()).collect(Collectors.toSet());
    }
}
