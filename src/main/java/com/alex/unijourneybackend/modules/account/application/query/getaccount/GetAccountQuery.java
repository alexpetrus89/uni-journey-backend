package com.alex.unijourneybackend.modules.account.application.query.getaccount;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.account.application.readmodel.AccountView;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** {@code GET /api/v1/accounts/{id}}; {@code actorUsername} is the administrator asking. */
public record GetAccountQuery(String actorUsername, UserId id) implements Query<AccountView> {}
