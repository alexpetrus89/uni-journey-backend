package com.alex.unijourneybackend.modules.user.web.controller;



import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.domain.exception.SelfRegistrationNotAllowedException;
import com.alex.unijourneybackend.modules.user.web.dto.request.RegistrationRequest;
import com.alex.unijourneybackend.modules.user.web.dto.response.RegistrationResponse;
import com.alex.unijourneybackend.modules.user.web.mapper.RegistrationMapper;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/registration")
public class RegistrationController {

    private final CommandBus commandBus;
    private final RegistrationMapper mapper;

    public RegistrationController(CommandBus commandBus, RegistrationMapper mapper) {
        this.commandBus = commandBus;
        this.mapper = mapper;
    }

    @PostMapping
    public ResponseEntity<RegistrationResponse> register(
        @Valid @RequestBody RegistrationRequest request
    ) {
        // Gli admin si creano solo da un altro admin (POST /api/v1/admins);
        // i professori si registrano qui solo con un codice d'invito emesso da un admin.
        Command<RegistrationResponse> command = switch (request.role()) {
            case STUDENT -> mapper.toStudentCommand(request);
            case PROFESSOR -> mapper.toInvitedProfessorCommand(request);
            case ADMIN -> throw new SelfRegistrationNotAllowedException(request.role().name());
        };

        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(commandBus.dispatch(command));
    }


}