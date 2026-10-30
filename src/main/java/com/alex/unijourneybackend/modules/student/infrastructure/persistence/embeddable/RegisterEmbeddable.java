package com.alex.unijourneybackend.modules.student.infrastructure.persistence.embeddable;

import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public record RegisterEmbeddable(

    @Column(name = "register", nullable = false, unique = true, length = Register.LENGTH)
    String value


) {}

