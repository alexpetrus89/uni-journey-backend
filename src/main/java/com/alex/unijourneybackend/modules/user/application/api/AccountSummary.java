package com.alex.unijourneybackend.modules.user.application.api;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** Read-only data of an account (personal data and roles), for the modules that own its profiles. */
public record AccountSummary(
    UserId id,
    String username,
    String firstName,
    String lastName,
    LocalDate dob,
    int age,
    String taxCode,
    String phone,
    String street,
    String city,
    String country,
    String zip,
    Set<RoleType> roles
) {

    public AccountSummary {
        roles = Set.copyOf(roles);
    }

    public static AccountSummary of(User user) {
        return new AccountSummary(
            user.getId(),
            user.getUsername(),
            user.getFirstName(),
            user.getLastName(),
            user.getDob(),
            user.getAge(),
            user.getPersonalId().value(),
            user.getPhoneNumber() == null ? null : user.getPhoneNumber().value(),
            user.getAddress().street(),
            user.getAddress().city(),
            user.getAddress().country(),
            user.getAddress().zipCode(),
            user.getRoles());
    }

    public boolean hasRole(RoleType role) { return roles.contains(role); }

    /** {@code ROLE_ADMIN}, {@code ROLE_PROFESSOR}, {@code ROLE_STUDENT}, in this order. */
    public List<String> roleAuthorities() { return RoleType.authoritiesOf(roles); }
}
