package com.alex.unijourneybackend.modules.user.infrastructure.persistence.embeddable;

import java.time.Instant;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public record AccountStateEmbeddable(

    @Column(nullable = false)
    boolean enabled,

    @Column(name = "locked_until")
    Instant lockedUntil,

    @Column
    LocalDate credentialsExpirationDate

) {}