package com.alex.unijourneybackend.modules.professor.application.api;

import java.util.Optional;

import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/**
 * Professor profile of an existing account. The account gets or loses the PROFESSOR role in the
 * same transaction; the returned account carries the updated roles.
 */
public interface ProfessorProfiles {

    /** Creates the professor profile (new professor code): 409 PROFILE_EXISTS if already a professor. */
    User addProfile(UserId accountId);

    /** Removes the professor profile: 409 LAST_PROFILE if it is the only profile of the account. */
    User removeProfile(UserId accountId);

    Optional<ProfessorProfileSummary> findProfile(UserId accountId);
}
