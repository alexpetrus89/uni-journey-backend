package com.alex.unijourneybackend.modules.auth.application.service;


public interface RedirectLoginService {

    /**
     * Redirects the user to the appropriate home page based on their role.
     * @param role the role of the user
     *              (e.g., "ROLE_STUDENT", "ROLE_PROFESSOR", "ROLE_ADMIN")
     * @return the URL to which the user should be redirected
     */
    String resolveRedirectUrlByRole(String role);

    /**
     * Home page of the session's active role; with no active role, the role chooser when the
     * account has several roles; a single role not active yet is ADMIN waiting for the second factor.
     * @param activeRole the active role ({@code ROLE_...}), null if none
     * @param roleCount how many roles the account has
     */
    default String resolveRedirectUrl(String activeRole, int roleCount) {
        if (activeRole != null) return resolveRedirectUrlByRole(activeRole);
        if (roleCount > 1) return chooseRoleUrl();
        return roleCount == 1 ? secondFactorUrl() : resolveRedirectUrlByRole("ROLE_GUEST");
    }

    /** Frontend page where an account with several roles picks the one to act with. */
    String chooseRoleUrl();

    /** Frontend page where an administrator proves (or enrolls) the second factor. */
    String secondFactorUrl();



}
