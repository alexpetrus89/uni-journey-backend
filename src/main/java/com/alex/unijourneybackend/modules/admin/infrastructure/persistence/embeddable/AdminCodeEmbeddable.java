package com.alex.unijourneybackend.modules.admin.infrastructure.persistence.embeddable;

import com.alex.unijourneybackend.modules.admin.domain.valueobject.AdminCode;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public record AdminCodeEmbeddable(

    @Column(name = "admin_code", nullable = false, unique = true, length = AdminCode.LENGTH)
    String value

) {}