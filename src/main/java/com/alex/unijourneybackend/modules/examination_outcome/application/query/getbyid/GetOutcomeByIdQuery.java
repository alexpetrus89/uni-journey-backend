package com.alex.unijourneybackend.modules.examination_outcome.application.query.getbyid;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.examination_outcome.web.dto.ExaminationOutcomeDto;

public record GetOutcomeByIdQuery(String username, Long id) implements Query<ExaminationOutcomeDto> {}
