package com.alex.unijourneybackend.modules.account.application.query.getmyaccount;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.account.application.readmodel.MyAccountView;

/** {@code GET /api/v1/me/account}: the logged-in account. */
public record GetMyAccountQuery(String username) implements Query<MyAccountView> {}
