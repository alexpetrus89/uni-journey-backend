package com.alex.unijourneybackend.modules.institution.application.query.getsettings;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.institution.application.readmodel.InstitutionSettings;

/** The profile to change, for the administrator. */
public record GetInstitutionSettingsQuery() implements Query<InstitutionSettings> {}
