package com.alex.unijourneybackend.modules.institution.application.query.getprofile;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.institution.application.api.InstitutionProfile;

/** The profile every page shows. */
public record GetInstitutionQuery() implements Query<InstitutionProfile> {}
