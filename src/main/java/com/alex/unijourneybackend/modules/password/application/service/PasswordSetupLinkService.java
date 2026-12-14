package com.alex.unijourneybackend.modules.password.application.service;

import java.util.Map;
import java.util.Objects;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.port.out.EmailMessage;
import com.alex.unijourneybackend.common.application.port.out.EmailSenderPort;
import com.alex.unijourneybackend.common.application.token.OneTimeTokens;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;

/**
 * First password of an account created by an administrator: a one-time link, sent by e-mail, to
 * the page that also serves the password reset ({@code ResetPasswordHandler} consumes the token).
 * The plain token only travels in the e-mail; the database keeps its hash.
 */
@Service
public class PasswordSetupLinkService {

    /** E-mail template (templates/mail/{html,text}/account-setup); wording in mail/messages.properties. */
    static final String TEMPLATE = "account-setup";
    /** Longer than a reset link: the holder did not ask for it and may read it days later. */
    static final int VALIDITY_HOURS = 72;
    static final String SETUP_PASSWORD_URL = "/reset-password?setup=1&token=";

    private static final Logger log = LoggerFactory.getLogger(PasswordSetupLinkService.class);

    private final UserRepositoryPort userPort;
    private final PasswordResetTokenWriter tokenWriter;
    private final EmailSenderPort emailSender;
    private final String frontendBaseUrl;

    public PasswordSetupLinkService(
        UserRepositoryPort userPort,
        PasswordResetTokenWriter tokenWriter,
        EmailSenderPort emailSender,
        @Value("${app.frontend.base-url}") String frontendBaseUrl
    ) {
        this.userPort = userPort;
        this.tokenWriter = tokenWriter;
        this.emailSender = emailSender;
        this.frontendBaseUrl = frontendBaseUrl;
    }

    public void send(String username) {
        Objects.requireNonNull(username, "username must not be null");
        userPort.findByUsername(username).ifPresentOrElse(user -> {
            String token = OneTimeTokens.newToken();
            tokenWriter.save(user.getId(), OneTimeTokens.hash(token), VALIDITY_HOURS * 60);
            emailSender.send(EmailMessage.of(user.getUsername(), TEMPLATE, Map.of(
                "firstName", user.getFirstName(),
                "link", frontendBaseUrl + SETUP_PASSWORD_URL + token,
                "hours", VALIDITY_HOURS)));
            log.info("Password setup link sent to a new account");
        }, () -> log.warn("Password setup requested for an account that no longer exists"));
    }
}
