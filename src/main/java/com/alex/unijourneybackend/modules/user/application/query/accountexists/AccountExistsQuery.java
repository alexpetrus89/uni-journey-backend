package com.alex.unijourneybackend.modules.user.application.query.accountexists;

import com.alex.unijourneybackend.common.application.bus.query.Query;

/** True if an active account already uses this e-mail (username) or this tax code (either may be null). */
public record AccountExistsQuery(String username, String taxCode) implements Query<Boolean> {}
