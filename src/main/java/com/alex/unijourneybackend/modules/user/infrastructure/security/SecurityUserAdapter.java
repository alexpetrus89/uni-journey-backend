package com.alex.unijourneybackend.modules.user.infrastructure.security;

import java.io.Serial;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;

import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import com.alex.unijourneybackend.modules.user.domain.model.User;

/**
 * Spring Security principal.
 * <p>
 * The HTTP session lives in Redis (Spring Session), so the principal is serialized: everything
 * needed after login (username, roles/permissions, account state) is copied into serializable
 * fields at construction. The {@link User} aggregate stays {@code transient}: it is available
 * only in the login request; after deserialization {@link #getUser()} returns null.
 * <p>
 * Implements {@link CredentialsContainer}: after authentication Spring Security erases the
 * password hash, so it never ends up in Redis.
 */
public class SecurityUserAdapter implements UserDetails, CredentialsContainer {

    @Serial
    private static final long serialVersionUID = 2L;

    private final transient User user;

    private final String username;
    private String password;
    // List.copyOf(...) of SimpleGrantedAuthority at runtime, both Serializable
    @SuppressWarnings("serial")
    private final List<GrantedAuthority> authorities;
    private final boolean accountNonLocked;
    private final boolean enabled;
    private final boolean credentialsNonExpired;

    public SecurityUserAdapter(User user) {
        this.user = Objects.requireNonNull(user);
        this.username = user.getUsername();
        this.password = user.getEncodedPasswordForAuth();
        this.authorities = authoritiesOf(user);
        this.accountNonLocked = !user.isLocked();
        this.enabled = user.isActive();
        this.credentialsNonExpired = user.hasValidCredentials();
    }

    private static List<GrantedAuthority> authoritiesOf(User user) {
        List<GrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority(user.primaryRole().authority()));
        user.primaryRole().permissions()

            .stream()
            .map(p -> new SimpleGrantedAuthority(p.name()))
            .forEach(authorities::add);
        return List.copyOf(authorities);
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
