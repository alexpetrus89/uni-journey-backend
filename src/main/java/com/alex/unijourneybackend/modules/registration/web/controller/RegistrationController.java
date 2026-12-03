package com.alex.unijourneybackend.modules.registration.web.controller;



import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.command.Command;
import java.util.Set;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.common.domain.exception.AccountExistsException;
import com.alex.unijourneybackend.common.domain.exception.SelfRegistrationNotAllowedException;
import com.alex.unijourneybackend.modules.user.web.dto.request.RegistrationRequest;
import com.alex.unijourneybackend.modules.user.application.query.accountexists.AccountExistsQuery;
import com.alex.unijourneybackend.modules.user.application.readmodel.RegistrationResult;
import com.alex.unijourneybackend.modules.professor.web.mapper.ProfessorRegistrationMapper;
import com.alex.unijourneybackend.modules.student.web.mapper.StudentRegistrationMapper;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;

/**
 * Public self-registration. It dispatches to the student or professor use case, so it lives in a
 * module of its own on top of both: neither user nor the role modules depend on it.
 * <p>
 * A person who already has an account (same e-mail or tax code) gets 409 ACCOUNT_EXISTS before
 * any other validation: they add the new profile from their account menu instead.
 */
@RestController
@RequestMapping("/api/v1/registration")
public class RegistrationController {

    private final CommandBus commandBus;
    private final QueryBus queryBus;
    private final Validator validator;
    private final StudentRegistrationMapper students;
    private final ProfessorRegistrationMapper professors;

    public RegistrationController(
        CommandBus commandBus,
        QueryBus queryBus,
        Validator validator,
        StudentRegistrationMapper students,
        ProfessorRegistrationMapper professors
    ) {
        this.commandBus = commandBus;
        this.queryBus = queryBus;
        this.validator = validator;
        this.students = students;
        this.professors = professors;
    }

    /**
     * The body is validated here and not with {@code @Valid}: the existing-account check must come
     * first, otherwise the unique e-mail / tax code constraints would answer a generic 400.
     */
    @PostMapping
    public ResponseEntity<RegistrationResult> register(
        @RequestBody RegistrationRequest request
    ) {
        if (Boolean.TRUE.equals(queryBus.dispatch(new AccountExistsQuery(request.username(), request.taxCode()))))
            throw new AccountExistsException();

        Set<ConstraintViolation<RegistrationRequest>> violations = validator.validate(request);
        if (!violations.isEmpty())
            throw new ConstraintViolationException(violations);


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