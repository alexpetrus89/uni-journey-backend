package com.alex.unijourneybackend.modules.institution.application.query.getnotices;

import java.util.List;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.institution.domain.model.Notice;

/** The notices to show now. */
public record GetNoticesOfTodayQuery() implements Query<List<Notice>> {}
