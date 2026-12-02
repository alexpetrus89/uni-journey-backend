package com.alex.unijourneybackend.modules.professor.web.mapper;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.professor.application.command.register.RegisterInvitedProfessorCommand;
import com.alex.unijourneybackend.modules.professor.application.command.register.RegisterProfessorCommand;
import com.alex.unijourneybackend.modules.user.web.dto.request.RegistrationRequest;

/** Maps the shared registration payload to the professor use cases. */
@Component
public class ProfessorRegistrationMapper {

    /** Professor created by an admin (POST /api/v1/professors). */
    public RegisterProfessorCommand toCommand(RegistrationRequest r) {
        return new RegisterProfessorCommand(
            r.username(),
            r.password(),
            r.confirm(),
            r.firstName(),
            r.lastName(),
            r.dob(),
            r.taxCode(),
            r.street(),
            r.city(),
            r.country(),
            r.zip(),
            r.phone()
        );
    }

    /** Public self-registration: allowed only with a valid invitation code. */
    public RegisterInvitedProfessorCommand toInvitedCommand(RegistrationRequest r) {
        return new RegisterInvitedProfessorCommand(toCommand(r), r.invitationCode());
    }
}
