package com.alex.unijourneybackend.modules.user.application.command.support;

import com.alex.unijourneybackend.common.application.events.PendingDomainEventsPublisher;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.application.readmodel.DeletionResult;
import com.alex.unijourneybackend.modules.user.application.readmodel.DeletionResultFactory;

public abstract class AbstractDeletionApplicationService {

    private final PendingDomainEventsPublisher publisher;
    private final DeletionResultFactory factory;

    protected AbstractDeletionApplicationService(
        PendingDomainEventsPublisher publisher,
        DeletionResultFactory factory
    ) {
        this.publisher = publisher;
        this.factory = factory;
    }

    /**
     * Publishes a user registered event.
     *
     * @param user the user who registered
     */
    protected void publishPendingDomainEvents(User user) {
        publisher.publish(user);
    }

    /**
     * Builds a user deletion response.
     *
     * @param user the user who deleted
     * @param role the profile the operation is about
     * @param referenceCode the reference code for the deletion
     * @return the user deletion response
     */
    protected DeletionResult buildDeletionResponse(User user, RoleType role, String referenceCode) {
        return factory.create(user, role, referenceCode);
    }


}
