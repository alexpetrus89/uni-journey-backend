package com.alex.unijourneybackend.modules.account.application.readmodel;

import java.time.LocalDate;
import java.util.List;

/**
 * The logged-in account as its holder sees it. Only the contact details can be changed by the
 * holder; identity data (name, date of birth, tax code) and the profile codes are read-only.
 *
 * @param roles {@code ROLE_ADMIN}, {@code ROLE_PROFESSOR}, {@code ROLE_STUDENT}, in this order
 * @param student the student profile, null if the account is not a student
 * @param professor the professor profile, null if the account is not a professor
 */
public record MyAccountView(
    String username,
    String firstName,
    String lastName,
    LocalDate dob,
    String taxCode,
    String phone,
    String street,
    String zipCode,
    String city,
    String country,
    List<String> roles,
    AccountView.StudentProfile student,
    AccountView.ProfessorProfile professor
) {}
