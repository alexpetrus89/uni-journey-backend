package com.alex.unijourneybackend.modules.user.application.command.support;

import com.alex.unijourneybackend.common.application.events.PendingDomainEventsPublisher;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.application.readmodel.RegistrationResult;
import com.alex.unijourneybackend.modules.user.application.readmodel.RegistrationResultFactory;



public abstract class AbstractRegistrationApplicationService {

    private final PendingDomainEventsPublisher publisher;
    private final RegistrationResultFactory factory;

    protected AbstractRegistrationApplicationService(
        PendingDomainEventsPublisher publisher,
        RegistrationResultFactory factory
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
     * @param role the profile the operation is about
     * @param referenceCode the reference code for the registration
     * @return the user registration response
     */
    protected RegistrationResult buildRegistrationResponse(User user, RoleType role, String referenceCode) {
        return factory.create(user, role, referenceCode);
    }


}
