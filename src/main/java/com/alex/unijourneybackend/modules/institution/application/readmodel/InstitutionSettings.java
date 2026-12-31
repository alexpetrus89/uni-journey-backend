package com.alex.unijourneybackend.modules.institution.application.readmodel;

import com.alex.unijourneybackend.modules.institution.domain.model.Institution;

/**
 * The profile as it is stored.
 *
 * @param logoVersion null without a logo
 * @param version     to send back with a change, which is refused when somebody else saved in the meantime
 */
public record InstitutionSettings(Institution institution, String logoVersion, long version) {}
