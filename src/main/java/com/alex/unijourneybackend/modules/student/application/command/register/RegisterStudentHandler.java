package com.alex.unijourneybackend.modules.student.application.command.register;

import java.util.Objects;

import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.application.events.PendingDomainEventsPublisher;
import com.alex.unijourneybackend.common.domain.exception.DataAccessServiceException;
import com.alex.unijourneybackend.modules.student.application.service.StudentProfileService;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.user.application.api.AccountManagement;
import com.alex.unijourneybackend.modules.user.application.api.NewAccount;
import com.alex.unijourneybackend.modules.user.application.command.support.AbstractRegistrationApplicationService;
import com.alex.unijourneybackend.modules.user.application.readmodel.RegistrationResult;
import com.alex.unijourneybackend.modules.user.application.readmodel.RegistrationResultFactory;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;

/** A new person registers as a student: a new account and its student profile, in one transaction. */
@Service
public class RegisterStudentHandler
    extends AbstractRegistrationApplicationService
    implements CommandHandler<RegisterStudentCommand, RegistrationResult> {

    private final AccountManagement accounts;
    private final StudentProfileService profiles;

    public RegisterStudentHandler(
        AccountManagement accounts,
        StudentProfileService profiles,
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
    public RegistrationResult handle(RegisterStudentCommand command) {
        User account = accounts.open(new NewAccount(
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
            command.phone()), RoleType.STUDENT);

        Student student = profiles.enroll(account.getId(), command.degreeCourse(), command.curriculum(), command.ordering(),
            command.externalDegree());
        Objects.requireNonNull(student, "Created student cannot be null");
        publishPendingDomainEvents(account);
        return buildRegistrationResponse(account, RoleType.STUDENT, student.getRegister().value());
    }


}
