package com.alex.unijourneybackend.modules.admin.application.query.myaccess;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.admin.application.api.AdminAccessView;

/** The signed-in account's admin access ({@code GET /api/v1/me/admin-access}): none if it is not an admin. */
public record GetMyAdminAccessQuery(String username) implements Query<AdminAccessView> {}
