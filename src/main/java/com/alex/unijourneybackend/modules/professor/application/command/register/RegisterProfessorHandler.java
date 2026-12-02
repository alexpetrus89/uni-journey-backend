package com.alex.unijourneybackend.modules.professor.application.command.register;

import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.domain.exception.DataAccessServiceException;
import com.alex.unijourneybackend.modules.professor.application.service.ProfessorRegister;
import com.alex.unijourneybackend.modules.user.web.dto.response.RegistrationResponse;

/** Creazione di un professore da parte di un admin ({@code POST /api/v1/professors}): nessun invito richiesto. */
@Service
public class RegisterProfessorHandler implements CommandHandler<RegisterProfessorCommand, RegistrationResponse> {

    private final ProfessorRegister register;

    public RegisterProfessorHandler(ProfessorRegister register) {
        this.register = register;
    }

    @Override
    @Transactional(rollbackFor = DataAccessServiceException.class)
    @Retryable(includes = DataAccessServiceException.class, maxRetries = 2, delay = 1000, multiplier = 2.0)
    public RegistrationResponse handle(RegisterProfessorCommand command) {
        return register.register(command);
    }


}
