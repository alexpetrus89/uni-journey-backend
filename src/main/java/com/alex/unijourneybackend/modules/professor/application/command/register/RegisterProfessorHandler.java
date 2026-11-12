package com.alex.unijourneybackend.modules.professor.application.command.register;

import java.util.Objects;

import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.application.events.PendingDomainEventsPublisher;
import com.alex.unijourneybackend.common.domain.exception.DataAccessServiceException;
import com.alex.unijourneybackend.modules.professor.application.factory.ProfessorFactory;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorRepositoryPort;
import com.alex.unijourneybackend.modules.professor.domain.model.Professor;
import com.alex.unijourneybackend.modules.professor.domain.service.ProfessorCodeGenerator;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.user.application.command.support.AbstractRegistrationApplicationService;
import com.alex.unijourneybackend.modules.user.web.dto.response.RegistrationResponse;
import com.alex.unijourneybackend.modules.user.web.factory.RegistrationResponseFactory;


@Service
public class RegisterProfessorHandler
    extends AbstractRegistrationApplicationService
    implements CommandHandler<RegisterProfessorCommand, RegistrationResponse> {

    private static final int MAX_PROFESSOR_CODE_GENERATION_ATTEMPTS = 5;

    private final ProfessorRepositoryPort port;
    private final ProfessorFactory factory;
    private final ProfessorCodeGenerator generator;

    public RegisterProfessorHandler(
        ProfessorRepositoryPort port,
        ProfessorFactory factory,
        ProfessorCodeGenerator generator,
        PendingDomainEventsPublisher publisher,
        RegistrationResponseFactory responseFactory
    ) {
        super(publisher, responseFactory);
        this.port = port;
        this.factory = factory;
        this.generator = generator;
    }


    @Override
    @Transactional(rollbackFor = DataAccessServiceException.class)
    @Retryable(
        retryFor = DataAccessServiceException.class,
        maxAttempts = 3,
        backoff = @Backoff(delay = 1000)
    )
    public RegistrationResponse handle(RegisterProfessorCommand command) {

        // 1. generazione codice professore univoco
        ProfessorCode code = generateUniqueProfessorCode();

        // 2. creazione entità in memoria — nessun accesso al DB, fuori dal wrapper
        Professor professor = factory.create(command, code);

        Objects.requireNonNull(professor, "Professor cannot be null");

        // 3. persistenza e pubblicazione evento
        Professor savedProfessor = port.create(professor);

        // 4. pubblicazione eventi pendenti
        publishPendingDomainEvents(savedProfessor);

        // 5. costruzione response
        return buildRegistrationResponse(savedProfessor, savedProfessor.getProfessorCode().value());
    }


    private ProfessorCode generateUniqueProfessorCode() {
        for (int attempt = 0; attempt < MAX_PROFESSOR_CODE_GENERATION_ATTEMPTS; attempt++) {
            ProfessorCode candidate = generator.generate();
            Objects.requireNonNull(candidate, "Generated professor code cannot be null");

            if (!port.existsByProfessorCode(candidate)) return candidate;
        }

        throw new DataAccessServiceException("Unable to generate a unique professor code after multiple attempts.");
    }


}
