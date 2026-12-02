package com.alex.unijourneybackend.modules.professor.application.service;

import java.util.Objects;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.application.events.PendingDomainEventsPublisher;
import com.alex.unijourneybackend.common.domain.exception.DataAccessServiceException;
import com.alex.unijourneybackend.modules.professor.application.command.register.RegisterProfessorCommand;
import com.alex.unijourneybackend.modules.professor.application.factory.ProfessorFactory;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorRepositoryPort;
import com.alex.unijourneybackend.modules.professor.domain.model.Professor;
import com.alex.unijourneybackend.modules.professor.domain.service.ProfessorCodeGenerator;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.user.application.command.support.AbstractRegistrationApplicationService;
import com.alex.unijourneybackend.modules.user.application.readmodel.RegistrationResult;
import com.alex.unijourneybackend.modules.user.application.readmodel.RegistrationResultFactory;

/**
 * Creazione di un professore, condivisa dai due ingressi: l'admin che lo crea direttamente e la
 * registrazione pubblica con invito. Volutamente senza {@code @Transactional}/{@code @Retryable}:
 * gira nella transazione dell'handler chiamante, che decide i confini e i retry.
 */
@Component
public class ProfessorRegister extends AbstractRegistrationApplicationService {

    private static final int MAX_PROFESSOR_CODE_GENERATION_ATTEMPTS = 5;

    private final ProfessorRepositoryPort port;
    private final ProfessorFactory factory;
    private final ProfessorCodeGenerator generator;

    public ProfessorRegister(
        ProfessorRepositoryPort port,
        ProfessorFactory factory,
        ProfessorCodeGenerator generator,
        PendingDomainEventsPublisher publisher,
        RegistrationResultFactory responseFactory
    ) {
        super(publisher, responseFactory);
        this.port = port;
        this.factory = factory;
        this.generator = generator;
    }

    public RegistrationResult register(RegisterProfessorCommand command) {
        ProfessorCode code = generateUniqueProfessorCode();

        Professor professor = factory.create(command, code);
        Objects.requireNonNull(professor, "Professor cannot be null");

        Professor saved = port.create(professor);
        publishPendingDomainEvents(saved);
        return buildRegistrationResponse(saved, saved.getProfessorCode().value());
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
