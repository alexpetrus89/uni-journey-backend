package com.alex.unijourneybackend.modules.user.infrastructure.persistence.embeddable;

import com.alex.unijourneybackend.modules.user.domain.valueobject.TaxCode;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public record TaxCodeEmbeddable(

    @Column(name = "tax_code", nullable = false, unique = true, length = TaxCode.LENGTH)
    String value

) {}
