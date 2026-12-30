package com.alex.unijourneybackend.modules.professor_duty.application.query.getmyduties;

import java.util.List;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.professor_duty.application.readmodel.MyDutyView;

/** The duties of the signed-in professor. */
public record GetMyDutiesQuery(String username) implements Query<List<MyDutyView>> {}
