package com.alex.unijourneybackend.modules.admin.application.query.getadmins;

import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.modules.admin.application.readmodel.AdminView;

import com.alex.unijourneybackend.common.application.bus.query.Query;

public record GetAdminsQuery(PageQuery pageQuery) implements Query<PageResult<AdminView>>{}