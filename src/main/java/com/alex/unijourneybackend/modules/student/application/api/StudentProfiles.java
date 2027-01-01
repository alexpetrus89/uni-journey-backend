package com.alex.unijourneybackend.modules.student.application.api;

import java.util.Optional;

import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.ExternalDegree;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/**
 * Student profile of an existing account. The account gets or loses the STUDENT role in the same
 * transaction; the returned account carries the updated roles.
 */
public interface StudentProfiles {

    /**
     * Creates the student profile and its study plan, exactly like the student registration.
     *
     * @param curriculum the one the plan copies; null: the first of the degree course, if it has any
     * @param declared   the bachelor's degree of another university, which a master's degree course asks for; null: none
     * @throws RuntimeException 409 PROFILE_EXISTS if the account is already a student, 409 CONFLICT_OF_INTEREST if the
     * initial plan contains a course the same person teaches.
     */
    User addProfile(UserId accountId, String degreeCourseName, String curriculum, String ordering, ExternalDegree declared);

    /**
     * For a registration still to be confirmed.
     *
     * @throws RuntimeException 400 EXTERNAL_DEGREE_REQUIRED for a master's degree course without a declared bachelor's degree
     */
    void requireEntry(String degreeCourseName, ExternalDegree declared);

    /** Removes the student profile: 409 LAST_PROFILE if it is the only profile of the account. */
    User removeProfile(UserId accountId);

    Optional<StudentProfileSummary> findProfile(UserId accountId);
}
