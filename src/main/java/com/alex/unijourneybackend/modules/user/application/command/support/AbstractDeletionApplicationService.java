package com.alex.unijourneybackend.modules.user.application.command.support;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

import com.alex.unijourneybackend.common.events.application.port.out.DomainEventPublisher;
import com.alex.unijourneybackend.modules.user.domain.event.UserDeletedEvent;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.web.dto.response.DeletionResponse;
import com.alex.unijourneybackend.modules.user.web.factory.DeletionResponseFactory;

public abstract class AbstractDeletionApplicationService {

    private final DomainEventPublisher publisher;
    private final DeletionResponseFactory factory;

    protected AbstractDeletionApplicationService(
        DomainEventPublisher publisher,
        DeletionResponseFactory factory
    ) {
        this.publisher = publisher;
        this.factory = factory;
    }


    /**
     * Publishes a user deleted event.
     *
     * @param user the user who was deleted
     */
    protected void publishUserDeletedEvent(User user) {

        UserDeletedEvent event = new UserDeletedEvent(
            user.getId().toString(),
            user.getUsername(),
            user.getRole(),
            "User deleted successfully",
            "USER_DELETED",
            Instant.now()
        );

        publisher.publish(Objects.requireNonNull(List.of(event), "Event list cannot be null"));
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
