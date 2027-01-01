package com.alex.unijourneybackend.modules.student.application.query.externaldegree;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.student.application.readmodel.MyExternalDegree;

public record GetMyExternalDegreeQuery(String username) implements Query<MyExternalDegree> {}
