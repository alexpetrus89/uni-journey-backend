package com.alex.unijourneybackend.modules.account.application.readmodel;

import java.util.List;
import java.util.Set;

import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;

/**
 * An account with its profiles, as an administrator sees it.
 *
 * @param roles {@code ROLE_ADMIN}, {@code ROLE_PROFESSOR}, {@code ROLE_STUDENT}, in this order
 * @param student the student profile, null if the account is not a student
 * @param professor the professor profile, null if the account is not a professor
 * @param addable the profiles the caller may add now (none on their own account)
 * @param removable the profiles the caller may remove now (never the last one, none on their own account)
 */
public record AccountView(
    String id,
    String username,
    String firstName,
    String lastName,
    String taxCode,
    List<String> roles,
    StudentProfile student,
    ProfessorProfile professor,
    Set<RoleType> addable,
    Set<RoleType> removable
) {

    public record StudentProfile(String register, String degreeCourse) {}

    public record ProfessorProfile(String professorCode) {}
}
