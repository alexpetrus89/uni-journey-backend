package com.alex.unijourneybackend.modules.admin.application.command.register;

import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.application.events.PendingDomainEventsPublisher;
import com.alex.unijourneybackend.common.domain.exception.DataAccessServiceException;
import com.alex.unijourneybackend.modules.admin.application.service.AdminProfileService;
import com.alex.unijourneybackend.modules.admin.domain.model.Admin;
import com.alex.unijourneybackend.modules.user.application.api.AccountManagement;
import com.alex.unijourneybackend.modules.user.application.api.NewAccount;
import com.alex.unijourneybackend.modules.user.application.command.support.AbstractRegistrationApplicationService;
import com.alex.unijourneybackend.modules.user.application.readmodel.RegistrationResult;
import com.alex.unijourneybackend.modules.user.application.readmodel.RegistrationResultFactory;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;

/**
 * The super admin creates another admin:
 * a new account and its admin profile, in one transaction. 
 */
@Service
public class RegisterAdminHandler
    extends AbstractRegistrationApplicationService
    implements CommandHandler<RegisterAdminCommand, RegistrationResult> {

    private final AccountManagement accounts;
    private final AdminProfileService profiles;

    public RegisterAdminHandler(
        AccountManagement accounts,
        AdminProfileService profiles,
        PendingDomainEventsPublisher publisher,
        RegistrationResultFactory responseFactory
    ) {
        super(publisher, responseFactory);
        this.accounts = accounts;
        this.profiles = profiles;
    }


    @Override
    @Transactional(rollbackFor = DataAccessServiceException.class)
    @Retryable(includes = DataAccessServiceException.class, maxRetries = 2, delay = 1000, multiplier = 2.0)
    public RegistrationResult handle(RegisterAdminCommand command) {
        User account = accounts.open(new NewAccount(
            command.username(),
            null,   // chosen by the new admin from the e-mailed link
            command.firstName(),
            command.lastName(),
            command.dob(),
            command.taxCode(),
            command.street(),
            command.city(),
            command.country(),
            command.zip(),
            command.phone()), RoleType.ADMIN);

        Admin admin = profiles.createProfile(account.getId(), command.permissions());
        publishPendingDomainEvents(account);
        return buildRegistrationResponse(account, RoleType.ADMIN, admin.getAdminCode().value());
    }


}
