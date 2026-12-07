package com.alex.unijourneybackend.modules.privacy.application.query.export;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.privacy.application.readmodel.PersonalDataExport;

import jakarta.validation.constraints.NotBlank;

public record ExportMyDataQuery(@NotBlank String username) implements Query<PersonalDataExport> {}
