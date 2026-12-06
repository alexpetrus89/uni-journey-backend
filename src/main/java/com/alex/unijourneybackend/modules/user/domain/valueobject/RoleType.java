package com.alex.unijourneybackend.modules.user.domain.valueobject;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.Objects;

public enum RoleType {

    ADMIN(0, Set.of(
        Permission.USER_READ,
        Permission.USER_WRITE,
        Permission.USER_DELETE,
        Permission.ADMIN_DISABLE,
        Permission.ADMIN_DELETE
    )),

    STUDENT(2, Set.of(
        Permission.USER_READ,
        Permission.STUDENT_ENROLL
    )),

    PROFESSOR(1, Set.of(
        Permission.USER_READ,
        Permission.PROFESSOR_GRADE
    ));

    /** Prefix of the Spring Security authority of a role ({@code ROLE_STUDENT}). */
    public static final String AUTHORITY_PREFIX = "ROLE_";

    /** Display order of the roles: ADMIN, PROFESSOR, STUDENT. */
    public static final Comparator<RoleType> BY_PRIORITY = Comparator.comparingInt(role -> Objects.requireNonNull(role).priority());

    private final int priority;
    private final Set<Permission> permissions;

    RoleType(int priority, Set<Permission> permissions) {
        this.priority = priority;
        this.permissions = permissions;
    }

    public Set<Permission> permissions() {
        return permissions;
    }

    public int priority() {
        return priority;
    }

    /** {@code ROLE_<NAME>}, the spelling used by Spring Security and by the REST API. */
    public String authority() {
        return AUTHORITY_PREFIX + name();
    }

    /** Parses {@code ROLE_STUDENT} or {@code STUDENT} (case-insensitive); empty if unknown. */
    public static Optional<RoleType> parse(String value) {
        if (value == null) return Optional.empty();
        String name = value.trim().toUpperCase(Locale.ROOT);
        if (name.startsWith(AUTHORITY_PREFIX)) name = name.substring(AUTHORITY_PREFIX.length());
        for (RoleType role : values())
            if (role.name().equals(name)) return Optional.of(role);
        return Optional.empty();
    }

    /** The roles sorted ADMIN, PROFESSOR, STUDENT, as authorities. */
    public static List<String> authoritiesOf(Collection<RoleType> roles) {
        return roles.stream().sorted(BY_PRIORITY).map(role -> Objects.requireNonNull(role).authority()).toList();
    }


}
