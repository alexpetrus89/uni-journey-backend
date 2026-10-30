package com.alex.unijourneybackend.modules.examination_appeal.application.query.getavailable;

import java.util.List;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.examination_appeal.web.dto.ExaminationAppealDto;

public record GetAvailableAppealsQuery(String username) implements Query<List<ExaminationAppealDto>> {}
