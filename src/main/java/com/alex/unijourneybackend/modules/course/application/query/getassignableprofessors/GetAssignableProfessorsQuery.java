package com.alex.unijourneybackend.modules.course.application.query.getassignableprofessors;

import java.util.List;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.course.application.readmodel.AssignableProfessorView;

/** The professors an administrator chooses from. */
public record GetAssignableProfessorsQuery() implements Query<List<AssignableProfessorView>> {}
