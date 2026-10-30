package com.alex.unijourneybackend.modules.admin.application.query.getbyid;

import java.util.Objects;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.common.application.query.getbyid.AbstractGetByIdApplicationService;
import com.alex.unijourneybackend.modules.admin.application.mapper.AdminMapper;
import com.alex.unijourneybackend.modules.admin.application.port.out.AdminRepositoryPort;
import com.alex.unijourneybackend.modules.admin.domain.model.Admin;
import com.alex.unijourneybackend.modules.admin.web.dto.AdminResponse;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;


@Service
public class GetAdminByIdHandler
    extends AbstractGetByIdApplicationService<UserId, Admin, AdminResponse>
    implements QueryHandler<GetAdminByIdQuery, AdminResponse> {

    private final AdminRepositoryPort port;
    private final AdminMapper mapper;

    public GetAdminByIdHandler(AdminRepositoryPort port, AdminMapper mapper) {
        this.port = port;
        this.mapper = mapper;
    }

    @Override
    @Transactional(readOnly = true)
    public AdminResponse handle(GetAdminByIdQuery query) {
        return getById(query.id());
    }

    @Override
    protected Optional<Admin> findById(UserId id) {
        return port.findById(Objects.requireNonNull(id, "id cannot be null"));
    }

    @Override
    protected AdminResponse toResponse(Admin admin) {
        return mapper.toResponse(admin);
    }

    @Override
    protected String entityName() {
        return "Admin";
    }


}
