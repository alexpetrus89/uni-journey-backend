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
     * account has several roles, the login page otherwise.
     * @param activeRole the active role ({@code ROLE_...}), null if none
     * @param roleCount how many roles the account has
     */
    default String resolveRedirectUrl(String activeRole, int roleCount) {
        if (activeRole != null) return resolveRedirectUrlByRole(activeRole);
        return roleCount > 1 ? chooseRoleUrl() : resolveRedirectUrlByRole("ROLE_GUEST");
    }

    /** Frontend page where an account with several roles picks the one to act with. */
    String chooseRoleUrl();



}
