package com.alex.unijourneybackend.modules.user.application.readmodel;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;

@Component
public class DeletionResultFactory {

    private static final String DELETION_SUCCESS_MESSAGE = "Deletion successful";

    /**
     * Creates a user deletion response.
     *
     * @param user the user who deleted
     * @param role the profile the operation is about
     * @param referenceCode the reference code for the deletion
     * @return the user deletion response
     */
    public DeletionResult create(User user, RoleType role, String referenceCode) {
        return new DeletionResult(
            user.getId().toString(),
            user.getUsername(),
            role.name(),
            DELETION_SUCCESS_MESSAGE,
            referenceCode
        );
    }


}
