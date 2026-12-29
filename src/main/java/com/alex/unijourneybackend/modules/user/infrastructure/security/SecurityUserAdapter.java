package com.alex.unijourneybackend.modules.user.infrastructure.security;

import java.io.Serial;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import com.alex.unijourneybackend.common.domain.exception.RoleNotGrantedException;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;

/**
 * Spring Security principal of an account.
 * <p>
 * An account may hold several roles, but it acts with one at a time: the <em>active role</em>.
 * The authorities are {@code ROLE_<ACTIVE>} plus the permissions of that role, nothing else; with
 * no active role the principal is authenticated but has no authority, so every role-protected URL
 * answers 403. An account with exactly one role gets it as active role at login; with more roles
 * the user picks one ({@code PUT /api/v1/auth/active-role}, see {@link #withActiveRole}).
 * <p>
 * The HTTP session lives in Redis (Spring Session), so the principal is serialized: everything
 * needed after login is copied into serializable fields at construction. The {@link User}
 * aggregate stays {@code transient}: it is available only in the login request; after
 * deserialization {@link #getUser()} returns null.
 * <p>
 * Implements {@link CredentialsContainer}: after authentication Spring Security erases the
 * password hash, so it never ends up in Redis.
 */
public class SecurityUserAdapter implements UserDetails, CredentialsContainer {

    @Serial
    // Unchanged on purpose: a session serialized before multi-role accounts still deserializes
    // (roles/activeRole are then null and derived from its single ROLE_ authority).
    private static final long serialVersionUID = 2L;

    private final transient User user;

    private final String username;
    private String password;
    /** Role names (RoleType#name) of the account, sorted ADMIN, PROFESSOR, STUDENT. */
    // An immutable JDK list of String at runtime: Serializable, though List does not say so. The declared
    // type stays List: a narrower one could not read the sessions already in Redis.
    @SuppressWarnings("serial")
    private final List<String> roles;
    /** RoleType#name of the active role, null if none is selected. */
    private final String activeRole;
    // An immutable JDK list of SimpleGrantedAuthority at runtime, both Serializable: as above
    @SuppressWarnings("serial")
    private final List<GrantedAuthority> authorities;
    /** Kept for the sessions already in Redis; always true (see {@link #isAccountNonLocked}). */
    private final boolean accountNonLocked;
    private final boolean enabled;
    private final boolean credentialsNonExpired;

    public SecurityUserAdapter(User user) {
        this.user = Objects.requireNonNull(user);
        this.username = user.getUsername();
        this.password = user.getEncodedPasswordForAuth();
        this.roles = RoleType
            .authoritiesOf(user.getRoles())
            .stream()
            .map(a -> a.substring(RoleType.AUTHORITY_PREFIX.length()))
            .toList();
        this.activeRole = roles.size() == 1 ? roles.get(0) : null;
        this.authorities = authoritiesOf(activeRole);
        this.accountNonLocked = true;
        this.enabled = user.isActive();
        this.credentialsNonExpired = user.hasValidCredentials();
    }

    private SecurityUserAdapter(SecurityUserAdapter source, String activeRole) {
        this.user = source.user;
        this.username = source.username;
        this.password = source.password;
        this.roles = source.roleNames();
        this.activeRole = activeRole;
        this.authorities = authoritiesOf(activeRole);
        this.accountNonLocked = source.accountNonLocked;
        this.enabled = source.enabled;
        this.credentialsNonExpired = source.credentialsNonExpired;
    }

    private static List<GrantedAuthority> authoritiesOf(String activeRole) {
        if (activeRole == null) return List.of();
        RoleType role = RoleType.valueOf(activeRole);
        List<GrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority(role.authority()));
        role.permissions()
            .stream()
            .map(p -> new SimpleGrantedAuthority(p.name()))
            .forEach(authorities::add);
        return List.copyOf(authorities);
    }

    /**
     * The same account acting with {@code role} (null: no active role).
     *
     * @throws RoleNotGrantedException if the account does not have {@code role}
     */
    public SecurityUserAdapter withActiveRole(RoleType role) {
        if (role == null) return new SecurityUserAdapter(this, null);
        if (!hasRole(role)) throw new RoleNotGrantedException(role.authority());
        return new SecurityUserAdapter(this, role.name());
    }

    /** All the roles of the account (not only the active one). */
    public Set<RoleType> getRoles() {
        Set<RoleType> result = EnumSet.noneOf(RoleType.class);
        roleNames().forEach(r -> result.add(RoleType.valueOf(r)));
        return result;
    }

    public boolean hasRole(RoleType role) {
        return role != null && roleNames().contains(role.name());
    }

    public Optional<RoleType> getActiveRole() {
        if (activeRole != null) return Optional.of(RoleType.valueOf(activeRole));
        return roles == null ? legacyRoles().stream().findFirst() : Optional.empty();
    }

    private List<String> roleNames() {
        return roles != null ? roles : legacyRoles().stream().map(role -> Objects.requireNonNull(role).name()).toList();
    }

    /** Sessions serialized before multi-role accounts: the single role is in the authorities. */
    private List<RoleType> legacyRoles() {
        return authorities.stream()
            .map(granted -> Objects.requireNonNull(granted).getAuthority())
            .filter(a -> a != null && a.startsWith(RoleType.AUTHORITY_PREFIX))
            .flatMap(a -> RoleType.parse(a).stream())
            .toList();
    }


    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getUsername() {
        return username;
    }

    /** Domain aggregate: present only in the request in which the user authenticates. */
    public User getUser() {
        return user;
    }

    @Override
    public void eraseCredentials() {
        this.password = null;
    }

    /**
     * The pause after wrong passwords concerns password sign-ins from unknown devices only, which
     * this class cannot tell apart: {@code LoginAttemptService#isPaused} applies it.
     */
    @Override public boolean isAccountNonLocked() { return accountNonLocked; }
    @Override public boolean isEnabled() { return enabled; }
    @Override public boolean isCredentialsNonExpired() { return credentialsNonExpired; }
    @Override public boolean isAccountNonExpired() { return true; }

    @Override
    public boolean equals(Object o) {
        return this == o || (o instanceof SecurityUserAdapter other && username.equals(other.username));
    }

    @Override
    public int hashCode() {
        return username.hashCode();
    }


}
