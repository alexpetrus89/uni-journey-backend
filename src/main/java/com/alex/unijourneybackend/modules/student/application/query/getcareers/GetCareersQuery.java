package com.alex.unijourneybackend.modules.student.application.query.getcareers;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.student.application.readmodel.CareersView;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/**
 * The careers of a student: of the logged-in account ({@code username}) or, for an administrator,
 * of the account {@code id}. Exactly one of the two is set.
 */
public record GetCareersQuery(String username, UserId id) implements Query<CareersView> {

    public static GetCareersQuery mine(String username) { return new GetCareersQuery(username, null); }

    public static GetCareersQuery of(UserId id) { return new GetCareersQuery(null, id); }
}
