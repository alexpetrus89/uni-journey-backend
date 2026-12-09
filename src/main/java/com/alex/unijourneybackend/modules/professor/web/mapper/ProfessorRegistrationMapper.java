package com.alex.unijourneybackend.modules.professor.web.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.alex.unijourneybackend.common.application.mapping.UniJourneyMapperConfig;
import com.alex.unijourneybackend.modules.professor.application.command.register.RegisterInvitedProfessorCommand;
import com.alex.unijourneybackend.modules.professor.application.command.register.RegisterProfessorCommand;
import com.alex.unijourneybackend.modules.user.web.dto.request.RegistrationRequest;

/** Maps the shared registration payload to the professor use cases. */
@Mapper(config = UniJourneyMapperConfig.class)
public interface ProfessorRegistrationMapper {

    /** Professor created by an admin (POST /api/v1/professors). */
    RegisterProfessorCommand toCommand(RegistrationRequest request);

    /** Public self-registration: allowed only with a valid invitation code. */
    @Mapping(target = "registration", source = "request")
    RegisterInvitedProfessorCommand toInvitedCommand(RegistrationRequest request);
}
