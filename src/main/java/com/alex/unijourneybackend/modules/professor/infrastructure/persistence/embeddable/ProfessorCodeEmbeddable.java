package com.alex.unijourneybackend.modules.professor.infrastructure.persistence.embeddable;

import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public record ProfessorCodeEmbeddable(
    @Column(name = "professor_code", nullable = false, unique = true, length = ProfessorCode.LENGTH)
    String value
) {}