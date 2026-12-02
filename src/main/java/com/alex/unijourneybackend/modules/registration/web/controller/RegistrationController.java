package com.alex.unijourneybackend.modules.registration.web.controller;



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
import com.alex.unijourneybackend.modules.user.application.readmodel.RegistrationResult;
import com.alex.unijourneybackend.modules.professor.web.mapper.ProfessorRegistrationMapper;
import com.alex.unijourneybackend.modules.student.web.mapper.StudentRegistrationMapper;

import jakarta.validation.Valid;

/**
 * Public self-registration. It dispatches to the student or professor use case, so it lives in a
 * module of its own on top of both: neither user nor the role modules depend on it.
 */
@RestController
@RequestMapping("/api/v1/registration")
public class RegistrationController {

    private final CommandBus commandBus;
    private final StudentRegistrationMapper students;
    private final ProfessorRegistrationMapper professors;

    public RegistrationController(
        CommandBus commandBus,
        StudentRegistrationMapper students,
        ProfessorRegistrationMapper professors
    ) {
        this.commandBus = commandBus;
        this.students = students;
        this.professors = professors;
    }

    @PostMapping
    public ResponseEntity<RegistrationResult> register(
        @Valid @RequestBody RegistrationRequest request
    ) {
        // Gli admin si creano solo da un altro admin (POST /api/v1/admins);
        // i professori si registrano qui solo con un codice d'invito emesso da un admin.
        Command<RegistrationResult> command = switch (request.role()) {
            case STUDENT -> students.toCommand(request);
            case PROFESSOR -> professors.toInvitedCommand(request);
            case ADMIN -> throw new SelfRegistrationNotAllowedException(request.role().name());
        };

        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(commandBus.dispatch(command));
    }


}