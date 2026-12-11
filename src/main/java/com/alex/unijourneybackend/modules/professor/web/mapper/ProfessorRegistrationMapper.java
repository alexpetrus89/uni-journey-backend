package com.alex.unijourneybackend.modules.professor.web.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.alex.unijourneybackend.common.application.mapping.UniJourneyMapperConfig;
import com.alex.unijourneybackend.modules.professor.application.command.create.CreateProfessorAccountCommand;
import com.alex.unijourneybackend.modules.professor.application.command.register.RegisterInvitedProfessorCommand;
import com.alex.unijourneybackend.modules.professor.application.command.register.RegisterProfessorCommand;
import com.alex.unijourneybackend.modules.user.web.dto.request.RegistrationRequest;
import com.alex.unijourneybackend.modules.user.web.dto.request.StaffAccountRequest;

/** Maps the shared registration payload to the professor use cases. */
@Mapper(config = UniJourneyMapperConfig.class)
public interface ProfessorRegistrationMapper {

    /** Professor created by an admin (POST /api/v1/professors): no password. */
    CreateProfessorAccountCommand toCommand(StaffAccountRequest request);

    /** The data and the chosen password of a public registration (used by {@link #toInvitedCommand}). */
    RegisterProfessorCommand toRegistration(RegistrationRequest request);

    /** Public self-registration: allowed only with a valid invitation code. */
    @Mapping(target = "registration", source = "request")
    RegisterInvitedProfessorCommand toInvitedCommand(RegistrationRequest request);
}
