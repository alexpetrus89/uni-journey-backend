package com.alex.unijourneybackend.modules.registration.application.command.request;

import java.time.Clock;
import java.util.Objects;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.application.port.out.EmailSenderPort;
import com.alex.unijourneybackend.common.application.token.OneTimeTokens;
import com.alex.unijourneybackend.modules.registration.application.port.out.PendingRegistrationRepositoryPort;
import com.alex.unijourneybackend.modules.registration.domain.model.PendingRegistration;
import com.alex.unijourneybackend.modules.registration.domain.model.RegistrationData;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;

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
 * So the public endpoint no longer tells anyone whether a tax code or an e-mail is registered.
 */
@Service
public class RequestRegistrationHandler implements CommandHandler<RequestRegistrationCommand, Void> {

    static final String ACTIVATION_PATH = "/activate-account?token=";

    static final String ACTIVATION_SUBJECT = "Confirm your registration - UniJourney";
    private static final String ACTIVATION_BODY = """
        Hello %s,

        to complete your registration to UniJourney, open this link and choose your password:
        %s

        The link expires in %d hours. If you didn't ask to register, ignore this e-mail: no account
        is created without it.""";

    static final String ALREADY_REGISTERED_SUBJECT = "You already have a UniJourney account";
    private static final String ALREADY_REGISTERED_BODY = """
        Hello,

        someone (probably you) tried to register to UniJourney with this e-mail address, which already
        has an account. Sign in at %s/login and, to become a student or a professor as well, add the
        profile from your account menu. If you forgot the password, use "Forgot password" on the
        sign-in page.

        If it wasn't you, you can ignore this e-mail.""";

    static final String TAX_CODE_IN_USE_SUBJECT = "Registration attempt with your tax code - UniJourney";
    private static final String TAX_CODE_IN_USE_BODY = """
        Hello %s,

        someone tried to register to UniJourney with your tax code and a different e-mail address.
        No account was created. If it was you, sign in with this address and add the profile from
        your account menu. If it wasn't you, contact the university's secretariat.""";

    private static final Logger log = LoggerFactory.getLogger(RequestRegistrationHandler.class);

    private final PendingRegistrationRepositoryPort port;
    private final AccountDirectory accounts;
    private final EmailSenderPort email;
    private final Clock clock;
    private final String frontendBaseUrl;

    public RequestRegistrationHandler(
        PendingRegistrationRepositoryPort port,
        AccountDirectory accounts,
        EmailSenderPort email,
        Clock clock,
        @Value("${app.frontend.base-url}") String frontendBaseUrl
    ) {
        this.port = port;
        this.accounts = accounts;
        this.email = email;
        this.clock = clock;
        this.frontendBaseUrl = frontendBaseUrl;
    }

    @Override
    @Transactional
    public Void handle(RequestRegistrationCommand command) {
        RegistrationData data = Objects.requireNonNull(command.data(), "data must not be null");

        if (accounts.findByUsername(data.username()).isPresent()) {
            log.info("Registration request for an e-mail that already has an account");
            email.sendEmail(data.username(), ALREADY_REGISTERED_SUBJECT, ALREADY_REGISTERED_BODY.formatted(frontendBaseUrl));
            return null;
        }

        Optional<AccountSummary> taxCodeHolder = accounts.findByTaxCode(data.taxCode());
        if (taxCodeHolder.isPresent()) {
            AccountSummary holder = taxCodeHolder.get();
            log.warn("Registration request with the tax code of account {} and another e-mail", holder.id());
            email.sendEmail(holder.username(), TAX_CODE_IN_USE_SUBJECT, TAX_CODE_IN_USE_BODY.formatted(holder.firstName()));
            return null;
        }

        String token = OneTimeTokens.newToken();
        port.save(PendingRegistration.create(OneTimeTokens.hash(token), data, clock.instant()));
        email.sendEmail(
            data.username(),
            ACTIVATION_SUBJECT,
            ACTIVATION_BODY.formatted(data.firstName(), frontendBaseUrl + ACTIVATION_PATH + token, PendingRegistration.VALIDITY.toHours()));
        log.info("Registration request waiting for confirmation: role={}", data.role());
        return null;
    }
}
