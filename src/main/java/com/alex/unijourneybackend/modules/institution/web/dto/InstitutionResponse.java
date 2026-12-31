package com.alex.unijourneybackend.modules.institution.web.dto;

import com.alex.unijourneybackend.modules.institution.application.api.InstitutionProfile;

/** The university as every page shows it. The logo, when there is one, is at {@code /institution/logo?v=<logoVersion>}. */
public record InstitutionResponse(
    String name,
    String englishName,
    String shortName,
    String color,
    String address,
    String phone,
    String email,
    String website,
    String logoVersion
) {

    public static InstitutionResponse of(InstitutionProfile profile) {
        return new InstitutionResponse(profile.name(), profile.englishName(), profile.shortName(), profile.color(), profile.address(),
            profile.phone(), profile.email(), profile.website(), profile.logoVersion());
    }
}
