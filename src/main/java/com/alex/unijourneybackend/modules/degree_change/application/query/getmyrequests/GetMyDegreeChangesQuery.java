package com.alex.unijourneybackend.modules.degree_change.application.query.getmyrequests;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.MyDegreeChanges;

/** The student's requests, closed ones too, the newest first. */
public record GetMyDegreeChangesQuery(String username) implements Query<MyDegreeChanges> {}
