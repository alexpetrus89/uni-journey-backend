package com.alex.unijourneybackend.modules.admin.application.api;

import java.util.Optional;

import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/**
 * Administrator profile of an existing account. The account gets or loses the ADMIN role in the
 * same transaction; the returned account carries the updated roles.
 */
public interface AdminProfiles {

    /** Creates the admin profile (new admin code): 409 PROFILE_EXISTS if already an admin. */
    User addProfile(UserId accountId);

    /** Removes the admin profile: 409 LAST_PROFILE if it is the only profile of the account. */
    User removeProfile(UserId accountId);

    /** The admin code of the account, if it has an admin profile. */
    Optional<String> findAdminCode(UserId accountId);


}
