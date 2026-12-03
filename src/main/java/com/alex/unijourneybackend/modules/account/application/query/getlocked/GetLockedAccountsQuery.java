package com.alex.unijourneybackend.modules.account.application.query.getlocked;

import java.util.List;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.account.application.readmodel.LockedAccountView;

/** {@code GET /api/v1/accounts/locked}; {@code actorUsername} is the administrator asking. */
public record GetLockedAccountsQuery(String actorUsername) implements Query<List<LockedAccountView>> {}
