package com.alex.unijourneybackend.modules.admin.application.query.getadmins;

import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.common.application.query.getpaged.AbstractGetPagedApplicationService;
import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.modules.admin.application.mapper.AdminMapper;
import com.alex.unijourneybackend.modules.admin.application.port.out.AdminRepositoryPort;
import com.alex.unijourneybackend.modules.admin.application.readmodel.AdminView;
import com.alex.unijourneybackend.modules.admin.domain.model.Admin;

@Service
public class GetAdminsHandler
    extends AbstractGetPagedApplicationService<Admin, AdminView>
    implements QueryHandler<GetAdminsQuery, PageResult<AdminView>> {

    private final AdminRepositoryPort port;
    private final AdminMapper mapper;

    public GetAdminsHandler(
        AdminRepositoryPort port,
        AdminMapper mapper
    ) {
        this.port = port;
        this.mapper = mapper;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<AdminView> handle(GetAdminsQuery query) {
        return getPaged(query.pageQuery());
    }

    @Override
    protected PageResult<Admin> findAll(PageQuery pageQuery) {
        return port.findAll(Objects.requireNonNull(pageQuery));
    }

    @Override
    protected AdminView toResponse(Admin admin) {
        return mapper.toResponse(admin);
    }


}
