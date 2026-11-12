package com.alex.unijourneybackend.modules.user.application.command.support;

import com.alex.unijourneybackend.common.application.events.PendingDomainEventsPublisher;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.web.dto.response.DeletionResponse;
import com.alex.unijourneybackend.modules.user.web.factory.DeletionResponseFactory;

public abstract class AbstractDeletionApplicationService {

    private final PendingDomainEventsPublisher publisher;
    private final DeletionResponseFactory factory;

    protected AbstractDeletionApplicationService(
        PendingDomainEventsPublisher publisher,
        DeletionResponseFactory factory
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
     * @param referenceCode the reference code for the deletion
     * @return the user deletion response
     */
    protected DeletionResponse buildDeletionResponse(User user, String referenceCode) {
        return factory.create(user, referenceCode);
    }


}
