package com.alex.unijourneybackend.modules.account.application.readmodel;

import java.time.Instant;
import java.time.LocalDate;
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
 * @param security lock state, failed sign-ins and password expiry
 * @param canUnlock the account is locked and is not the caller's
 * @param canResetPassword the account is not the caller's (they use the normal password flows)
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
    Set<RoleType> removable,
    Security security,
    boolean canUnlock,
    boolean canResetPassword
) {

    /**
     * @param locked password sign-ins are paused after wrong passwords in a row
     * @param lockedUntil end of the pause; null without one, or if only a reset or an unlock ends it
     * @param passwordExpiresOn null if the password never expires
     * @param passwordExpired true from that day on: the holder can sign in again only after a reset
     */
    public record Security(
        boolean locked,
        Instant lockedUntil,
        int failedLoginAttempts,
        Instant lastFailedLogin,
        LocalDate passwordExpiresOn,
        boolean passwordExpired
    ) {}

    public record StudentProfile(String register, String degreeCourse) {}

    public record ProfessorProfile(String professorCode) {}


}
