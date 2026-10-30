package com.alex.unijourneybackend.modules.user.infrastructure.persistence.embeddable;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Embeddable;

@Embeddable
public record UserIdEmbeddable(UUID id) implements Serializable {

    public UserIdEmbeddable { Objects.requireNonNull(id); }

    public static UserIdEmbeddable of(UUID id) { return new UserIdEmbeddable(id); }


}


