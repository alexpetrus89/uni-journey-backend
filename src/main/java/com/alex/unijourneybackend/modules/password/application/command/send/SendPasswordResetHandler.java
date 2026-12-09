package com.alex.unijourneybackend.modules.password.application.command.send;

import java.util.Objects;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.application.port.out.EmailSenderPort;
import com.alex.unijourneybackend.modules.password.application.service.PasswordResetTokenWriter;
import com.alex.unijourneybackend.modules.password.application.support.ResetTokens;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;


@Service
public class SendPasswordResetHandler
    implements CommandHandler<SendPasswordResetCommand, Void> {

    private static final int TOKEN_EXPIRY_MINUTES = 30;
    private static final String BODY_MESSAGE = """
        Click here to reset your password: %s

        This link expires in %d minutes.
        If you didn't request this, ignore this email.""";
    private static final String SUBJECT = "Password reset - UniJourney";
    private static final String RESET_PASSWORD_URL = "/reset-password?token=";

    private final EmailSenderPort emailSender;
    private final UserRepositoryPort userPort;
    private final PasswordResetTokenWriter tokenWriter;
    private final String frontendBaseUrl;

    public SendPasswordResetHandler(
        EmailSenderPort emailSender,
        UserRepositoryPort userPort,
        PasswordResetTokenWriter tokenWriter,
        @Value("${app.frontend.base-url}") String frontendBaseUrl
    ) {
        this.emailSender = emailSender;
        this.userPort = userPort;
        this.tokenWriter = tokenWriter;
        this.frontendBaseUrl = frontendBaseUrl;
    }


    @Override
    public Void handle(SendPasswordResetCommand command) {
        String email = Objects.requireNonNull(command.email(), "email must not be null"); // command.email();
        // Silenzioso se l'utente non esiste: non riveliamo se l'email è registrata
        userPort.findByUsername(email).ifPresent(user -> {
            String tokenValue = ResetTokens.newToken();

            // transazione reale su bean separato, niente self-invocation; only the hash is stored
            tokenWriter.save(user.getId(), ResetTokens.hash(tokenValue), TOKEN_EXPIRY_MINUTES);

            String link = frontendBaseUrl + RESET_PASSWORD_URL + tokenValue;

            emailSender.sendEmail(
                user.getUsername(),
                SUBJECT,
                String.format(BODY_MESSAGE, link, TOKEN_EXPIRY_MINUTES)
            );
        });
        return null;
    }


}
