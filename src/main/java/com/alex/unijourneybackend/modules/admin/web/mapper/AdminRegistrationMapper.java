package com.alex.unijourneybackend.modules.admin.web.mapper;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.admin.application.command.register.RegisterAdminCommand;
import com.alex.unijourneybackend.modules.user.web.dto.request.RegistrationRequest;

/** Maps the shared registration payload to the admin use case. */
@Component
public class AdminRegistrationMapper {

    public RegisterAdminCommand toCommand(RegistrationRequest r) {
        return new RegisterAdminCommand(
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


}
