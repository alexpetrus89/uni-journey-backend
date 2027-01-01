package com.alex.unijourneybackend.modules.user.web.dto.request;

import java.time.LocalDate;

import com.alex.unijourneybackend.common.validation.annotation.ValidCountry;
import com.alex.unijourneybackend.modules.user.domain.valueobject.ExternalDegree;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

/** The bachelor's degree of another university, declared by who enrols in a master's degree course. */
public record ExternalDegreeRequest(
    @NotBlank @Size(max = ExternalDegree.TEXT_MAX_LENGTH) String university,
    @NotBlank @Size(max = ExternalDegree.TEXT_MAX_LENGTH) String title,
    @ValidCountry String country,
    @NotNull @PastOrPresent LocalDate awardedOn,
    @Size(max = ExternalDegree.GRADE_MAX_LENGTH) String grade
) {

    public ExternalDegree toDomain() { return new ExternalDegree(university, title, country, awardedOn, grade); }

    /** Null-safe: most requests declare nothing. */
    public static ExternalDegree toDomain(ExternalDegreeRequest request) { return request == null ? null : request.toDomain(); }

    public static ExternalDegreeRequest of(ExternalDegree degree) {
        return degree == null ? null
            : new ExternalDegreeRequest(degree.university(), degree.title(), degree.country(), degree.awardedOn(), degree.grade());
    }
}
