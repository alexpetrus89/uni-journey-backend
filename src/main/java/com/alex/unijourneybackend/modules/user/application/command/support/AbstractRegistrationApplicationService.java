package com.alex.unijourneybackend.modules.user.application.command.support;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

import com.alex.unijourneybackend.common.events.application.port.out.DomainEventPublisher;
import com.alex.unijourneybackend.modules.user.domain.event.UserRegisteredEvent;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.web.dto.response.RegistrationResponse;
import com.alex.unijourneybackend.modules.user.web.factory.RegistrationResponseFactory;



public abstract class AbstractRegistrationApplicationService {

    private final DomainEventPublisher publisher;
    private final RegistrationResponseFactory factory;

    protected AbstractRegistrationApplicationService(
        DomainEventPublisher publisher,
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
    protected void publishUserRegisteredEvent(User user) {

        UserRegisteredEvent event = new UserRegisteredEvent(
            user.getId().toString(),
            user.getUsername(),
            user.getRole(),
            "User registered successfully",
            "USER_REGISTERED",
            Instant.now()
        );

        publisher.publish(Objects.requireNonNull(List.of(event), "Event list cannot be null"));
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
