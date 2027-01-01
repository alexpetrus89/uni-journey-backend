package com.alex.unijourneybackend.modules.registration.web.controller;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.common.domain.exception.DomainValidationException;
import com.alex.unijourneybackend.common.domain.exception.SelfRegistrationNotAllowedException;
import com.alex.unijourneybackend.modules.professor.web.mapper.ProfessorRegistrationMapper;
import com.alex.unijourneybackend.modules.registration.application.command.activate.ActivateRegistrationCommand;
import com.alex.unijourneybackend.modules.registration.application.command.request.RequestRegistrationCommand;
import com.alex.unijourneybackend.modules.registration.application.query.getpending.GetPendingRegistrationQuery;
import com.alex.unijourneybackend.modules.registration.domain.model.RegistrationData;
import com.alex.unijourneybackend.modules.registration.web.dto.ActivationRequest;
import com.alex.unijourneybackend.modules.registration.web.dto.PublicRegistrationRequest;
import com.alex.unijourneybackend.modules.student.web.mapper.StudentRegistrationMapper;
import com.alex.unijourneybackend.modules.user.application.readmodel.RegistrationResult;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.web.dto.request.ExternalDegreeRequest;
import com.alex.unijourneybackend.modules.user.web.dto.request.RegistrationRequest;

import jakarta.validation.Valid;

/**
 * Public self-registration of students and invited professors, confirmed by e-mail.
 * <ol>
 *   <li>{@code POST /api/v1/registration}: the form, without password. Always 202 with the same
 *       body, whatever is already registered: the outcome is told by e-mail (activation link, or a
 *       notice to the existing account), so the endpoint reveals no e-mail and no tax code.</li>
 *   <li>{@code POST /api/v1/registration/activation}: the link's token and the chosen password. The
 *       account is created by the student or professor use case, as before.</li>
 * </ol>
 * It lives in a module of its own on top of student and professor: neither depends on it.
 */
@RestController
@RequestMapping("/api/v1/registration")
public class RegistrationController {

    static final String REQUESTED_MESSAGE =
        "Check your e-mail: we sent you the link to complete the registration.";

    private final CommandBus commandBus;
    private final QueryBus queryBus;
    private final StudentRegistrationMapper students;
    private final ProfessorRegistrationMapper professors;

    public RegistrationController(
        CommandBus commandBus,
        QueryBus queryBus,
        StudentRegistrationMapper students,
        ProfessorRegistrationMapper professors
    ) {
        this.commandBus = commandBus;
        this.queryBus = queryBus;
        this.students = students;
        this.professors = professors;
    }

    @PostMapping
    public ResponseEntity<Map<String, String>> register(@Valid @RequestBody PublicRegistrationRequest request) {
        // Gli admin si creano solo da un altro admin (POST /api/v1/admins);
        // i professori si registrano qui solo con un codice d'invito emesso da un admin.
        switch (request.role()) {
            case ADMIN -> throw new SelfRegistrationNotAllowedException(request.role().name());
            case STUDENT -> {
                if (isBlank(request.degreeCourse()) || isBlank(request.ordering()))
                    throw new DomainValidationException("Degree course and ordering are mandatory for students.");
            }
            case PROFESSOR -> {
                if (isBlank(request.invitationCode()))
                    throw new DomainValidationException("An invitation code is mandatory for professors.");
            }
        }

        commandBus.dispatch(new RequestRegistrationCommand(new RegistrationData(
            request.username(),
            request.firstName().trim(),
            request.lastName().trim(),
            request.dob(),
            request.taxCode(),
            request.street().trim(),
            request.city().trim(),
            request.country(),
            request.zip().trim(),
            request.phone().trim(),
            request.role(),
            request.role() == RoleType.STUDENT ? request.degreeCourse().trim() : null,
            request.role() == RoleType.STUDENT && !isBlank(request.curriculum()) ? request.curriculum().trim() : null,
            request.role() == RoleType.STUDENT ? request.ordering().trim() : null,
            request.role() == RoleType.PROFESSOR ? request.invitationCode().trim() : null,
            request.role() == RoleType.STUDENT ? ExternalDegreeRequest.toDomain(request.externalDegree()) : null)));

        return ResponseEntity.status(HttpStatus.ACCEPTED).body(Map.of("message", REQUESTED_MESSAGE));
    }

    @PostMapping("/activation")
    public ResponseEntity<RegistrationResult> activate(@Valid @RequestBody ActivationRequest request) {
        RegistrationData data = queryBus.dispatch(new GetPendingRegistrationQuery(request.token()));
        RegistrationRequest registration = new RegistrationRequest(
            data.username(),
            request.password(),
            request.confirm(),
            data.firstName(),
            data.lastName(),
            data.dob(),
            data.taxCode(),
            data.street(),
            data.city(),
            data.country(),
            data.zip(),
            data.phone(),
            data.role(),
            data.degreeCourse(),
            data.curriculum(),
            data.ordering(),
            data.invitationCode(),
            ExternalDegreeRequest.of(data.externalDegree()));

        Command<RegistrationResult> command = switch (data.role()) {
            case STUDENT -> students.toCommand(registration);
            case PROFESSOR -> professors.toInvitedCommand(registration);
            case ADMIN -> throw new SelfRegistrationNotAllowedException(data.role().name());
        };

        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(commandBus.dispatch(new ActivateRegistrationCommand(request.token(), command)));
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
