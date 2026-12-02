package com.alex.unijourneybackend.modules.professor.application.query.getbyid;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.professor.application.readmodel.ProfessorView;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;


public record GetProfessorByIdQuery(UserId id) implements Query<ProfessorView>{}
