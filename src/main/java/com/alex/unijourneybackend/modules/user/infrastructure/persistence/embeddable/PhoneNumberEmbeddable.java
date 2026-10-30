package com.alex.unijourneybackend.modules.user.infrastructure.persistence.embeddable;

import com.alex.unijourneybackend.modules.user.domain.valueobject.PhoneNumber;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;


@Embeddable
public record PhoneNumberEmbeddable(

    @Column(name = "phone", length = PhoneNumber.PHONE_MAX_LENGTH)
    String value

) {}
