package com.alex.unijourneybackend.modules.user.infrastructure.persistence.embeddable;

import com.alex.unijourneybackend.modules.user.domain.valueobject.Address;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/**
 * {@code zip_code} keeps the five digits every version reads; a postcode of another form goes in {@code postal_code}, and
 * {@code zip_code} is then {@link #ELSEWHERE}. Any other {@code zip_code} wins: the previous version may have written it later.
 */
@Embeddable
public record AddressEmbeddable(

    @Column(name = "street", nullable = false, length = Address.STREET_MAX_LENGTH, columnDefinition = "TEXT")
    String street,

    @Column(name = "city", nullable = false, length = Address.CITY_MAX_LENGTH , columnDefinition = "TEXT")
    String city,

    @Column(name = "country", nullable = false, length = Address.COUNTRY_MAX_LENGTH, columnDefinition = "TEXT")
    String country,

    @Column(name = "zip_code", nullable = false, length = 10)
    String zipCode,

    @Column(name = "postal_code", length = 10)
    String postalCode

) {

    private static final String ELSEWHERE = "00000";

    public static AddressEmbeddable of(Address address) {
        boolean fiveDigits = address.zipCode().matches("\\d{5}");
        return new AddressEmbeddable(address.street(), address.city(), address.country(),
            fiveDigits ? address.zipCode() : ELSEWHERE, fiveDigits ? null : address.zipCode());
    }

    public Address toDomain() {
        return new Address(street, city, country, ELSEWHERE.equals(zipCode) && postalCode != null ? postalCode : zipCode);
    }
}
