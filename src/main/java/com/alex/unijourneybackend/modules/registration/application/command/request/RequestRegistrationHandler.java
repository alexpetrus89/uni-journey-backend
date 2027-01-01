package com.alex.unijourneybackend.modules.registration.application.command.request;

import java.time.Clock;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.application.port.out.EmailMessage;
import com.alex.unijourneybackend.common.application.port.out.EmailSenderPort;
import com.alex.unijourneybackend.common.application.token.OneTimeTokens;
import com.alex.unijourneybackend.modules.registration.application.port.out.PendingRegistrationRepositoryPort;
import com.alex.unijourneybackend.modules.registration.domain.model.PendingRegistration;
import com.alex.unijourneybackend.modules.registration.domain.model.RegistrationData;
import com.alex.unijourneybackend.modules.professor.application.api.ProfessorInvitations;
import com.alex.unijourneybackend.modules.student.application.api.StudentProfiles;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;
import com.alex.unijourneybackend.modules.user.domain.valueobject.Address;
import com.alex.unijourneybackend.modules.user.domain.valueobject.PersonalId;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;

/**
 * Registration with e-mail confirmation. The caller always gets the same answer; what happens is
 * told by e-mail, to an address that the person controls:
 * <ul>
 *   <li>the e-mail already has an account: that address is told to sign in and add the profile
 *       from the account menu;</li>
 *   <li>the tax code belongs to another account: the holder of that account is warned (nothing is
 *       sent to the address that was entered);</li>
 *   <li>otherwise the request waits in {@code auth.pending_registrations} and the address gets the
 *       activation link, where the password is chosen.</li>
 * </ul>
 * A professor's invitation code is checked first, whatever is registered: a wrong code is the only
 * refusal the caller sees, and it says nothing about the existing accounts.
 * So the public endpoint no longer tells anyone whether a tax code or an e-mail is registered.
 */
@Service
public class RequestRegistrationHandler implements CommandHandler<RequestRegistrationCommand, Void> {

    /** E-mail templates (templates/mail/{html,text}/<name>); wording in mail/messages.properties. */
    static final String ACTIVATION_TEMPLATE = "registration-activation";
    static final String ALREADY_REGISTERED_TEMPLATE = "registration-already-registered";
    static final String TAX_CODE_IN_USE_TEMPLATE = "registration-tax-code-in-use";

    private static final Logger log = LoggerFactory.getLogger(RequestRegistrationHandler.class);

    private final PendingRegistrationRepositoryPort port;
    private final AccountDirectory accounts;
    private final ProfessorInvitations invitations;
    private final StudentProfiles students;
    private final EmailSenderPort email;
    private final Clock clock;
    private final String frontendBaseUrl;
    private final String activationPath;

    public RequestRegistrationHandler(
        PendingRegistrationRepositoryPort port,
        AccountDirectory accounts,
        ProfessorInvitations invitations,
        StudentProfiles students,
        EmailSenderPort email,
        Clock clock,
        @Value("${app.frontend.base-url}") String frontendBaseUrl,
        @Value("${app.frontend.activation-path}") String activationPath
    ) {
        this.port = port;
        this.accounts = accounts;
        this.invitations = invitations;
        this.students = students;
        this.email = email;
        this.clock = clock;
        this.frontendBaseUrl = frontendBaseUrl;
        this.activationPath = activationPath;
    }

    @Override
    @Transactional
    public Void handle(RequestRegistrationCommand command) {
        RegistrationData data = Objects.requireNonNull(command.data(), "data must not be null");
        // refused now, not when the e-mail link is opened; it says nothing about who is registered
        PersonalId.parse(data.taxCode());
        new Address(data.street(), data.city(), data.country(), data.zip());
        if (data.role() == RoleType.PROFESSOR)
            invitations.requireRedeemable(data.invitationCode(), data.username());
        if (data.role() == RoleType.STUDENT) students.requireEntry(data.degreeCourse(), data.externalDegree());

        if (accounts.findByUsername(data.username()).isPresent()) {
            log.info("Registration request for an e-mail that already has an account");
            email.send(EmailMessage.of(data.username(), ALREADY_REGISTERED_TEMPLATE, Map.of("loginUrl", frontendBaseUrl + "/login")));
            return null;
        }

        Optional<AccountSummary> taxCodeHolder = accounts.findByTaxCode(data.taxCode());
        if (taxCodeHolder.isPresent()) {
            AccountSummary holder = taxCodeHolder.get();
            log.warn("Registration request with the tax code of account {} and another e-mail", holder.id());
            email.send(EmailMessage.of(holder.username(), TAX_CODE_IN_USE_TEMPLATE, Map.of("firstName", holder.firstName())));
            return null;
        }

        String token = OneTimeTokens.newToken();
        port.save(PendingRegistration.create(OneTimeTokens.hash(token), data, clock.instant()));
        email.send(EmailMessage.of(data.username(), ACTIVATION_TEMPLATE, Map.of(
            "firstName", data.firstName(),
            "link", frontendBaseUrl + activationPath + "#token=" + token,
            "hours", PendingRegistration.VALIDITY.toHours())));
        log.info("Registration request waiting for confirmation: role={}", data.role());
        return null;
    }


}
