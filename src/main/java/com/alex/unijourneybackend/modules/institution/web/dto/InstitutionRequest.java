package com.alex.unijourneybackend.modules.institution.web.dto;

import com.alex.unijourneybackend.modules.institution.domain.model.BrandColor;
import com.alex.unijourneybackend.modules.institution.domain.model.Institution;
import com.alex.unijourneybackend.modules.institution.domain.model.Language;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** {@code PUT /institution-settings}: the whole profile, on top of the version read. An empty optional field is removed. */
public record InstitutionRequest(
    @NotBlank @Size(max = Institution.NAME_MAX_LENGTH) String name,
    @Size(max = Institution.NAME_MAX_LENGTH) String englishName,
    @NotBlank @Size(max = Institution.SHORT_NAME_MAX_LENGTH) String shortName,
    @NotBlank String color,
    @Size(max = Institution.ADDRESS_MAX_LENGTH) String address,
    @Size(max = Institution.PHONE_MAX_LENGTH) String phone,
    @Size(max = Institution.EMAIL_MAX_LENGTH) String email,
    @Size(max = Institution.WEBSITE_MAX_LENGTH) String website,
    @NotNull Language language,
    @NotNull Long version
) {

    public Institution toInstitution() {
        return new Institution(name, englishName, shortName, new BrandColor(color), address, phone, email, website, language);
    }
}
