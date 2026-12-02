package com.alex.unijourneybackend.modules.admin.application.query.getbyid;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.admin.application.readmodel.AdminView;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

public record GetAdminByIdQuery(UserId id) implements Query<AdminView>{}
