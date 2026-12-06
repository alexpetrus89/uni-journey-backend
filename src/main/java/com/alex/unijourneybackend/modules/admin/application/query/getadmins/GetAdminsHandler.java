package com.alex.unijourneybackend.modules.admin.application.query.getadmins;

import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.modules.admin.application.mapper.AdminMapper;
import com.alex.unijourneybackend.modules.admin.application.port.out.AdminRepositoryPort;
import com.alex.unijourneybackend.modules.admin.application.readmodel.AdminView;
import com.alex.unijourneybackend.modules.admin.domain.model.Admin;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** Admin profiles, each joined with its account (loaded in one query per page). */
@Service
public class GetAdminsHandler implements QueryHandler<GetAdminsQuery, PageResult<AdminView>> {

    private final AdminRepositoryPort port;
    private final AccountDirectory accounts;
    private final AdminMapper mapper;

    public GetAdminsHandler(AdminRepositoryPort port, AccountDirectory accounts, AdminMapper mapper) {
        this.port = port;
        this.accounts = accounts;
        this.mapper = mapper;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<AdminView> handle(GetAdminsQuery query) {
        PageResult<Admin> page = port.findAll(Objects.requireNonNull(query.pageQuery(), "pageQuery cannot be null"));
        Map<UserId, AccountSummary> byId = accounts.findAllById(page.content().stream().map(admin -> Objects.requireNonNull(admin).getId()).toList());
        return page.map(admin -> mapper.toResponse(admin,
            Objects.requireNonNull(byId.get(admin.getId()), () -> "Account of admin " + admin.getId() + " not found")));
    }


}
