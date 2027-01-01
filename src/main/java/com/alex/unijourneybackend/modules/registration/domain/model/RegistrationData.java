package com.alex.unijourneybackend.modules.registration.domain.model;

import java.time.LocalDate;
import java.util.Locale;
import java.util.Objects;

import com.alex.unijourneybackend.modules.user.domain.valueobject.ExternalDegree;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;

/**
 * What a person entered to register, waiting for the e-mail confirmation. No password: it is
 * chosen when the link is opened, so nothing secret is kept while the request waits.
 */
public record RegistrationData(
    String username,
    String firstName,
    String lastName,
    LocalDate dob,
    String taxCode,
    String street,
    String city,
    String country,
    String zip,
    String phone,
    RoleType role,
    String degreeCourse,
    String curriculum,
    String ordering,
    String invitationCode,
    ExternalDegree externalDegree
) {

    public RegistrationData {
        Objects.requireNonNull(username, "username must not be null");
        Objects.requireNonNull(role, "role must not be null");
        username = username.trim().toLowerCase(Locale.ROOT);
        taxCode = taxCode == null ? null : taxCode.trim().toUpperCase(Locale.ROOT);
    }

    @Override
    public String toString() {   // personal data stays out of the logs
        return "RegistrationData[username=" + username + ", role=" + role + "]";
    }
}
