package com.alex.unijourneybackend.modules.user.application.command.support;

import com.alex.unijourneybackend.common.application.events.PendingDomainEventsPublisher;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.web.dto.response.RegistrationResponse;
import com.alex.unijourneybackend.modules.user.web.factory.RegistrationResponseFactory;



public abstract class AbstractRegistrationApplicationService {

    private final PendingDomainEventsPublisher publisher;
    private final RegistrationResponseFactory factory;

    protected AbstractRegistrationApplicationService(
        PendingDomainEventsPublisher publisher,
        RegistrationResponseFactory factory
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
     * Builds a user registration response.
     *
     * @param user the user who registered
     * @param referenceCode the reference code for the registration
     * @return the user registration response
     */
    protected RegistrationResponse buildRegistrationResponse(User user, String referenceCode) {
        return factory.create(user, referenceCode);
    }


}
