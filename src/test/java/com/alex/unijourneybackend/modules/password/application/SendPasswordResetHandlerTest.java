package com.alex.unijourneybackend.modules.password.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import com.alex.unijourneybackend.common.application.port.out.EmailMessage;
import com.alex.unijourneybackend.common.application.port.out.EmailSenderPort;
import com.alex.unijourneybackend.common.application.token.OneTimeTokens;
import com.alex.unijourneybackend.modules.password.application.command.send.SendPasswordResetCommand;
import com.alex.unijourneybackend.modules.password.application.command.send.SendPasswordResetHandler;
import com.alex.unijourneybackend.modules.password.application.service.PasswordResetTokenWriter;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** "Forgot password": the token is in the link's fragment, stored as a hash and in no log. */
@ExtendWith(OutputCaptureExtension.class)
class SendPasswordResetHandlerTest {

    private final EmailSenderPort emails = mock(EmailSenderPort.class);
    private final UserRepositoryPort users = mock(UserRepositoryPort.class);
    private final PasswordResetTokenWriter tokens = mock(PasswordResetTokenWriter.class);
    private final SendPasswordResetHandler handler = new SendPasswordResetHandler(emails, users, tokens, "https://uni.example");

    @Test
    void theTokenTravelsOnlyInTheFragmentOfTheLink(CapturedOutput output) {
        UserId id = UserId.newId();
        User anna = mock(User.class);
        when(anna.getId()).thenReturn(id);
        when(anna.getUsername()).thenReturn("anna@unijourney.test");
        when(users.findByUsername("anna@unijourney.test")).thenReturn(Optional.of(anna));

        handler.handle(new SendPasswordResetCommand("anna@unijourney.test"));

        ArgumentCaptor<EmailMessage> sent = ArgumentCaptor.forClass(EmailMessage.class);
        verify(emails).send(sent.capture());
        String link = sent.getValue().model().get("link").toString();
        assertThat(link).startsWith("https://uni.example/reset-password#token=");
        String token = link.substring(link.indexOf('=') + 1);
        verify(tokens).save(eq(id), eq(OneTimeTokens.hash(token)), eq(30));
        assertThat(output.getAll()).doesNotContain(token);
    }

    @Test
    void anUnknownAddressGetsNothing() {
        when(users.findByUsername("nobody@unijourney.test")).thenReturn(Optional.empty());

        handler.handle(new SendPasswordResetCommand("nobody@unijourney.test"));

        verifyNoInteractions(emails, tokens);
    }
}
