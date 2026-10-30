package com.alex.unijourneybackend.modules.examination_appeal.application.query.getbooked;

import java.util.List;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.examination_appeal.web.dto.ExaminationAppealDto;

public record GetBookedAppealsQuery(String username) implements Query<List<ExaminationAppealDto>> {}
