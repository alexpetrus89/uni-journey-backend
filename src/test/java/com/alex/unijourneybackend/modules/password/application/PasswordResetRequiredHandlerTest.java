package com.alex.unijourneybackend.modules.password.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.alex.unijourneybackend.common.application.port.out.EmailSenderPort;
import com.alex.unijourneybackend.common.application.port.out.EmailMessage;
import com.alex.unijourneybackend.common.application.token.OneTimeTokens;
import com.alex.unijourneybackend.common.events.application.dto.DomainEventEnvelope;
import com.alex.unijourneybackend.modules.password.application.service.PasswordResetTokenWriter;
import com.alex.unijourneybackend.modules.password.application.service.PasswordSetupLinkService;
import com.alex.unijourneybackend.modules.password.infrastructure.handler.PasswordResetRequiredHandler;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import com.alex.unijourneybackend.modules.user.domain.event.PasswordResetRequiredEvent;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

import tools.jackson.databind.json.JsonMapper;

/** A reset started by an administrator: the link goes to the holder, and only there. */
class PasswordResetRequiredHandlerTest {

    @Test
    void theHolderGetsALinkWhoseTokenIsStoredHashed() {
        JsonMapper json = JsonMapper.builder().build();
        UserRepositoryPort users = mock(UserRepositoryPort.class);
        PasswordResetTokenWriter tokens = mock(PasswordResetTokenWriter.class);
        EmailSenderPort emails = mock(EmailSenderPort.class);
        UserId id = UserId.newId();
        User anna = mock(User.class);
        when(anna.getId()).thenReturn(id);
        when(anna.getUsername()).thenReturn("anna@unijourney.test");
        when(anna.getFirstName()).thenReturn("Anna");
        when(users.findByUsername("anna@unijourney.test")).thenReturn(Optional.of(anna));
        PasswordResetRequiredEvent event = PasswordResetRequiredEvent.create(id.toString(), "anna@unijourney.test");

        new PasswordResetRequiredHandler(json, new PasswordSetupLinkService(users, tokens, emails, "https://uni.example"))
            .handle(new DomainEventEnvelope(event.eventType(), event.eventId(), json.writeValueAsString(event)));

        ArgumentCaptor<EmailMessage> sent = ArgumentCaptor.forClass(EmailMessage.class);
        verify(emails).send(sent.capture());
        assertThat(sent.getValue().to()).isEqualTo("anna@unijourney.test");
        assertThat(sent.getValue().template()).isEqualTo("administrator-reset");
        String link = sent.getValue().model().get("link").toString();
        assertThat(link).startsWith("https://uni.example/reset-password#token=");
        String token = link.substring(link.indexOf('=') + 1);
        verify(tokens).save(eq(id), eq(OneTimeTokens.hash(token)), eq(24 * 60));
        assertThat(json.writeValueAsString(event)).doesNotContain(token);
    }
}
