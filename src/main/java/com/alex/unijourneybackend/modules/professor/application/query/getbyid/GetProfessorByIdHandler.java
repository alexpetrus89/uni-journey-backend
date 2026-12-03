package com.alex.unijourneybackend.modules.professor.application.query.getbyid;

import java.util.Objects;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.common.application.query.getbyid.AbstractGetByIdApplicationService;
import com.alex.unijourneybackend.modules.professor.application.mapper.ProfessorMapper;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorRepositoryPort;
import com.alex.unijourneybackend.modules.professor.domain.model.Professor;
import com.alex.unijourneybackend.modules.professor.application.readmodel.ProfessorView;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;


@Service
public class GetProfessorByIdHandler
    extends AbstractGetByIdApplicationService<UserId, Professor, ProfessorView>
    implements QueryHandler<GetProfessorByIdQuery, ProfessorView> {

    private final ProfessorRepositoryPort port;
    private final ProfessorMapper mapper;
    private final AccountDirectory accounts;

    public GetProfessorByIdHandler(ProfessorRepositoryPort port, ProfessorMapper mapper, AccountDirectory accounts) {
        this.port = port;
        this.mapper = mapper;
        this.accounts = accounts;
    }

    @Override
    @Transactional(readOnly = true)
    public ProfessorView handle(GetProfessorByIdQuery query) {
        return getById(query.id());
    }

    @Override
    protected Optional<Professor> findById(UserId id) {
        return port.findById(Objects.requireNonNull(id, "id cannot be null"));
    }

    @Override
    protected ProfessorView toResponse(Professor professor) {
        return mapper.toResponse(professor, accounts.requireById(professor.getId()));

    }

    @Override
    protected String entityName() {
        return "Professor";
    }


}
