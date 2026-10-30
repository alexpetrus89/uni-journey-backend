package com.alex.unijourneybackend.modules.user.infrastructure.persistence.embeddable;

import com.alex.unijourneybackend.modules.user.domain.valueobject.Address;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public record AddressEmbeddable(

    @Column(name = "street", nullable = false, length = Address.STREET_MAX_LENGTH, columnDefinition = "TEXT")
    String street,

    @Column(name = "city", nullable = false, length = Address.CITY_MAX_LENGTH , columnDefinition = "TEXT")
    String city,

    @Column(name = "country", nullable = false, length = Address.COUNTRY_MAX_LENGTH, columnDefinition = "TEXT")
    String country,

    @Column(name = "zip_code", nullable = false, length = 10)
    String zipCode

) {}