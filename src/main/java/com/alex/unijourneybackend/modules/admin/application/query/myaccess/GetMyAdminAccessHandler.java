package com.alex.unijourneybackend.modules.admin.application.query.myaccess;

import java.util.Set;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.admin.application.api.AdminAccess;
import com.alex.unijourneybackend.modules.admin.application.api.AdminAccessView;

@Service
public class GetMyAdminAccessHandler implements QueryHandler<GetMyAdminAccessQuery, AdminAccessView> {

    private final AdminAccess access;

    public GetMyAdminAccessHandler(AdminAccess access) {
        this.access = access;
    }

    @Override
    public AdminAccessView handle(GetMyAdminAccessQuery query) {
        // the super admin's id goes only to the super admin
        return access.forUsername(query.username())
            .map(view -> view.superAdmin() ? view : new AdminAccessView(view.accountId(), false, view.permissions(), null))
            .orElseGet(() -> new AdminAccessView(null, false, Set.of(), null));
    }
}
