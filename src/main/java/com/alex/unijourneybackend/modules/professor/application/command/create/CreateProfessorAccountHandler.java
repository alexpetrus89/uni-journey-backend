package com.alex.unijourneybackend.modules.professor.application.command.create;

import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.domain.exception.DataAccessServiceException;
import com.alex.unijourneybackend.modules.professor.application.service.ProfessorRegister;
import com.alex.unijourneybackend.modules.user.application.api.NewAccount;
import com.alex.unijourneybackend.modules.user.application.readmodel.RegistrationResult;

/**
 * Creazione di un professore da parte di un admin: nessun invito e nessuna password. L'account
 * nasce con un segreto casuale; il {@code UserRegisteredEvent} segnala che il professore deve
 * scegliere la password, e il modulo password gli manda il link via e-mail.
 */
@Service
public class CreateProfessorAccountHandler implements CommandHandler<CreateProfessorAccountCommand, RegistrationResult> {

    private final ProfessorRegister register;

    public CreateProfessorAccountHandler(ProfessorRegister register) {
        this.register = register;
    }

    @Override
    @Transactional(rollbackFor = DataAccessServiceException.class)
    @Retryable(includes = DataAccessServiceException.class, maxRetries = 2, delay = 1000, multiplier = 2.0)
    public RegistrationResult handle(CreateProfessorAccountCommand command) {
        return register.createAccount(new NewAccount(
            command.username(),
            null,   // chosen by the professor from the e-mailed link
            command.firstName(),
            command.lastName(),
            command.dob(),
            command.taxCode(),
            command.street(),
            command.city(),
            command.country(),
            command.zip(),
            command.phone()));
    }
}
