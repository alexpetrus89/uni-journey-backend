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
 * Links an administrator's action sends to the holder of an account: the first password of a new
 * account, or a new password after a reset. A one-time link, sent by e-mail, to
 * the page that also serves the password reset ({@code ResetPasswordHandler} consumes the token).
 * The plain token only travels in the e-mail, in the fragment of the link (never sent to a server, so in
 * no access log); the database keeps its hash.
 */
@Service
public class PasswordSetupLinkService {

    /** E-mail template (templates/mail/{html,text}/account-setup); wording in mail/messages.properties. */
    static final String TEMPLATE = "account-setup";
    /** Longer than a reset link: the holder did not ask for it and may read it days later. */
    static final int VALIDITY_HOURS = 72;
    static final String SETUP_PASSWORD_URL = "/reset-password?setup=1#token=";

    /** Reset started by an administrator (templates/mail/{html,text}/administrator-reset). */
    static final String RESET_TEMPLATE = "administrator-reset";

    static final int RESET_VALIDITY_HOURS = 24;

    static final String RESET_PASSWORD_URL = "/reset-password#token=";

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
        send(username, TEMPLATE, SETUP_PASSWORD_URL, VALIDITY_HOURS);
    }

    /** The current password no longer works: the holder chooses the next one. */
    public void sendReset(String username) {
        send(username, RESET_TEMPLATE, RESET_PASSWORD_URL, RESET_VALIDITY_HOURS);
    }

    private void send(String username, String template, String url, int validityHours) {
        Objects.requireNonNull(username, "username must not be null");
        userPort.findByUsername(username).ifPresentOrElse(user -> {
            String token = OneTimeTokens.newToken();
            tokenWriter.save(user.getId(), OneTimeTokens.hash(token), validityHours * 60);
            emailSender.send(EmailMessage.of(user.getUsername(), template, Map.of(
                "firstName", user.getFirstName(),
                "link", frontendBaseUrl + url + token,
                "hours", validityHours)));
            log.info("Password link sent ({})", template);
        }, () -> log.warn("Password link requested for an account that no longer exists"));
    }
}
