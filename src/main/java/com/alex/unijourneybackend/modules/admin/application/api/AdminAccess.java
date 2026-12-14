package com.alex.unijourneybackend.modules.admin.application.api;

import java.util.Optional;

/**
 * What an administrator may reach, read on every request to the admin area (auth module's
 * {@code AdminAreaAuthorizationManager}) and by the frontend ({@code GET /api/v1/me/admin-access}).
 * Read from the database each time: a change of permissions applies at once, without a new sign-in.
 */
@FunctionalInterface
public interface AdminAccess {

    /** The access of the account signed in as {@code username}; empty if it has no admin profile. */
    Optional<AdminAccessView> forUsername(String username);
}
