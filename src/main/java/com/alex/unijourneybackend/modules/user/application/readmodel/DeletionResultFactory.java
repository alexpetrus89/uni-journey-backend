package com.alex.unijourneybackend.modules.user.application.readmodel;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.application.readmodel.DeletionResult;

@Component
public class DeletionResultFactory {

    private static final String DELETION_SUCCESS_MESSAGE = "Deletion successful";

    /**
     * Creates a user deletion response.
     *
     * @param user the user who deleted
     * @param referenceCode the reference code for the deletion
     * @return the user deletion response
     */
    public DeletionResult create(User user, String referenceCode) {
        return new DeletionResult(
            user.getId().toString(),
            user.getUsername(),
            user.getRole().name(),
            DELETION_SUCCESS_MESSAGE,
            referenceCode
        );
    }


}
