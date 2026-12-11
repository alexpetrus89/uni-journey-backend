package com.alex.unijourneybackend.modules.professor.application.service;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.application.events.PendingDomainEventsPublisher;
import com.alex.unijourneybackend.modules.professor.application.command.register.RegisterProfessorCommand;
import com.alex.unijourneybackend.modules.professor.domain.model.Professor;
import com.alex.unijourneybackend.modules.user.application.api.AccountManagement;
import com.alex.unijourneybackend.modules.user.application.api.NewAccount;
import com.alex.unijourneybackend.modules.user.application.command.support.AbstractRegistrationApplicationService;
import com.alex.unijourneybackend.modules.user.application.readmodel.RegistrationResult;
import com.alex.unijourneybackend.modules.user.application.readmodel.RegistrationResultFactory;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;

/**
 * Creazione di un professore (nuovo account + profilo), condivisa dai due ingressi: l'admin che lo
 * crea direttamente e la registrazione pubblica con invito. Volutamente senza
 * {@code @Transactional}/{@code @Retryable}: gira nella transazione dell'handler chiamante, che
 * decide i confini e i retry.
 */
@Component
public class ProfessorRegister extends AbstractRegistrationApplicationService {

    private final AccountManagement accounts;
    private final ProfessorProfileService profiles;

    public ProfessorRegister(
        AccountManagement accounts,
        ProfessorProfileService profiles,
        PendingDomainEventsPublisher publisher,
        RegistrationResultFactory responseFactory
    ) {
        super(publisher, responseFactory);
        this.accounts = accounts;
        this.profiles = profiles;
    }

    /** Public registration with invitation: the password is the one chosen by the professor. */
    public RegistrationResult register(RegisterProfessorCommand command) {
        return createAccount(new NewAccount(
            command.username(),
            command.password(),
            command.firstName(),
            command.lastName(),
            command.dob(),
            command.taxCode(),
            command.street(),
            command.city(),
            command.country(),
            command.zip(),
            command.phone()));
    }

    /** A null password: created by an admin, the professor chooses it from the e-mailed link. */
    public RegistrationResult createAccount(NewAccount data) {
        User account = accounts.open(data, RoleType.PROFESSOR);

        Professor professor = profiles.createProfile(account.getId());
        publishPendingDomainEvents(account);
        return buildRegistrationResponse(account, RoleType.PROFESSOR, professor.getProfessorCode().value());
    }
}
