package com.alex.unijourneybackend.modules.auth.infrastructure.security.session;

import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.FactorGrantedAuthority;

import com.alex.unijourneybackend.modules.mfa.domain.model.SecondFactorMethod;

/**
 * The factors a session has proved: Spring Security's {@link FactorGrantedAuthority}, each with the
 * time it was obtained, kept in the authentication next to the active role's authorities.
 */
public final class SecondFactorProof {

    /** After this long an administrator proves the second factor again, however active the session. */
    public static final Duration MAX_AGE = Duration.ofHours(12);

    /** Actions that cannot be undone, or that decide who is administrator: whoever is here now. */
    public static final Duration CRITICAL_ACTION = Duration.ofMinutes(5);

    /** Every request of the Vault UI is checked: 5 minutes would interrupt the work there. */
    public static final Duration VAULT = Duration.ofMinutes(30);

    private static final Set<String> SECOND_FACTORS = Arrays.stream(SecondFactorMethod.values())
        .map(SecondFactorProof::authorityOf).collect(Collectors.toUnmodifiableSet());

    private SecondFactorProof() { }

    static String authorityOf(SecondFactorMethod method) { return "FACTOR_" + method.name(); }

    /** When the second factor was last proved; empty if it never was. */
    public static Optional<Instant> provedAt(Collection<? extends GrantedAuthority> authorities) {
        return factorsIn(authorities).stream()
            .filter(factor -> SECOND_FACTORS.contains(factor.getAuthority()))
            .map(FactorGrantedAuthority::getIssuedAt)
            .max(Comparator.naturalOrder());
    }

    public static boolean proved(Collection<? extends GrantedAuthority> authorities, Instant now) {
        return provedWithin(authorities, now, MAX_AGE);
    }

    public static boolean provedWithin(Collection<? extends GrantedAuthority> authorities, Instant now, Duration maxAge) {
        return provedAt(authorities).filter(at -> now.isBefore(at.plus(maxAge))).isPresent();
    }

    static List<FactorGrantedAuthority> factorsIn(Collection<? extends GrantedAuthority> authorities) {
        return authorities.stream()
            .filter(FactorGrantedAuthority.class::isInstance)
            .map(FactorGrantedAuthority.class::cast)
            .toList();
    }
}
