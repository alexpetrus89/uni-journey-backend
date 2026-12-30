package com.alex.unijourneybackend.modules.professor_duty.application.query.getduties;

import java.util.List;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.professor_duty.application.readmodel.DutyView;

/** The duties of a degree course with who holds them, for the administrator. */
public record GetDutiesQuery(String degreeCourseName) implements Query<List<DutyView>> {}
