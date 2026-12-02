package com.alex.unijourneybackend.modules.admin.application.factory;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.modules.admin.application.command.register.RegisterAdminCommand;
import com.alex.unijourneybackend.modules.admin.domain.model.Admin;
import com.alex.unijourneybackend.modules.admin.domain.valueobject.AdminCode;
import com.alex.unijourneybackend.modules.password_policy.domain.policy.PasswordRuleEngine;
import com.alex.unijourneybackend.modules.user.domain.factory.AbstractUserRegistrationFactory;
import com.alex.unijourneybackend.modules.user.domain.port.PasswordEncoderPort;


@Service
public class AdminFactory
    extends AbstractUserRegistrationFactory<Admin> {

    private final PasswordEncoderPort encoder;
    private final PasswordRuleEngine ruleEngine;

    public AdminFactory(PasswordEncoderPort encoder, PasswordRuleEngine ruleEngine) {
        this.encoder = encoder;
        this.ruleEngine = ruleEngine;
    }

    public Admin create(RegisterAdminCommand command, AdminCode adminCode) {
        Admin admin = new Admin(
            command.username(),
            command.firstName(),
            command.lastName(),
            command.dob(),
            buildTaxCode(command.taxCode()),
            buildAddress(command.street(), command.city(), command.country(), command.zip()),
            adminCode
        );

        return initializeCredentials(admin, command.phone(), encoder, ruleEngine, command.password());
    }


}
