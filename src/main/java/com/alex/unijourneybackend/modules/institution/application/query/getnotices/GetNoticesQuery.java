package com.alex.unijourneybackend.modules.institution.application.query.getnotices;

import java.util.List;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.institution.domain.model.Notice;

/** All the notices, for the administrator. */
public record GetNoticesQuery() implements Query<List<Notice>> {}
