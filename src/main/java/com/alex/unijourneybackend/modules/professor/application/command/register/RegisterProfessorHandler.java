package com.alex.unijourneybackend.modules.professor.application.command.register;

import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.domain.exception.DataAccessServiceException;
import com.alex.unijourneybackend.modules.professor.application.service.ProfessorRegistrar;
import com.alex.unijourneybackend.modules.user.web.dto.response.RegistrationResponse;

/** Creazione di un professore da parte di un admin ({@code POST /api/v1/professors}): nessun invito richiesto. */
@Service
public class RegisterProfessorHandler implements CommandHandler<RegisterProfessorCommand, RegistrationResponse> {

    private final ProfessorRegistrar registrar;

    public RegisterProfessorHandler(ProfessorRegistrar registrar) {
        this.registrar = registrar;
    }

    @Override
    @Transactional(rollbackFor = DataAccessServiceException.class)
    @Retryable(
        retryFor = DataAccessServiceException.class,
        maxAttempts = 3,
        backoff = @Backoff(delay = 1000)
    )
    public RegistrationResponse handle(RegisterProfessorCommand command) {
        return registrar.register(command);
    }
}
