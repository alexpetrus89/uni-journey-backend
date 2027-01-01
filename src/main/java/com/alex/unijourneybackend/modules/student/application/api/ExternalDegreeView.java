package com.alex.unijourneybackend.modules.student.application.api;

import java.time.Instant;
import java.time.LocalDate;

import com.alex.unijourneybackend.modules.student.domain.model.DegreeDeclaration;
import com.alex.unijourneybackend.modules.student.domain.enums.DeclarationStatus;

public record ExternalDegreeView(
    String university, String title, String country, LocalDate awardedOn, String grade,
    DeclarationStatus status, String reasons, Instant declaredAt, Instant decidedAt, long version
) {

    public static ExternalDegreeView of(DegreeDeclaration declaration) {
        var degree = declaration.degree();
        return new ExternalDegreeView(degree.university(), degree.title(), degree.country(), degree.awardedOn(), degree.grade(),
            declaration.status(), declaration.reasons(), declaration.declaredAt(), declaration.decidedAt(), declaration.version());
    }
}
