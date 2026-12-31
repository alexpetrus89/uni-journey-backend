package com.alex.unijourneybackend.modules.institution.application.query.getlogo;

import java.util.Optional;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.institution.application.api.InstitutionLogo;

/** The logo, if there is one. */
public record GetInstitutionLogoQuery() implements Query<Optional<InstitutionLogo>> {}
