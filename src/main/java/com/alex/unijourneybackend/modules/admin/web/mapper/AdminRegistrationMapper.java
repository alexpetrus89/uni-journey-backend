package com.alex.unijourneybackend.modules.admin.web.mapper;

import org.mapstruct.Mapper;

import com.alex.unijourneybackend.common.application.mapping.UniJourneyMapperConfig;
import com.alex.unijourneybackend.modules.admin.application.command.register.RegisterAdminCommand;
import com.alex.unijourneybackend.modules.user.web.dto.request.RegistrationRequest;

/** Maps the shared registration payload to the admin use case. */
@Mapper(config = UniJourneyMapperConfig.class)
public interface AdminRegistrationMapper {

    RegisterAdminCommand toCommand(RegistrationRequest request);
}
