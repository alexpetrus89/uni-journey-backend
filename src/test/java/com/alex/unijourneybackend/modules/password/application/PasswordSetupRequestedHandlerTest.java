package com.alex.unijourneybackend.modules.password.application;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.common.events.application.dto.DomainEventEnvelope;
import com.alex.unijourneybackend.modules.password.application.service.PasswordSetupLinkService;
import com.alex.unijourneybackend.modules.password.infrastructure.handler.PasswordSetupRequestedHandler;
import com.alex.unijourneybackend.modules.user.domain.event.UserRegisteredEvent;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;

import tools.jackson.databind.json.JsonMapper;

/** Only accounts created by an administrator get the e-mail to choose the first password. */
class PasswordSetupRequestedHandlerTest {

    private final JsonMapper json = JsonMapper.builder().build();
    private final PasswordSetupLinkService links = mock(PasswordSetupLinkService.class);
    private final PasswordSetupRequestedHandler handler = new PasswordSetupRequestedHandler(json, links);

    @Test
    void accountCreatedByAnAdministratorGetsTheLink() {
        UserRegisteredEvent event = UserRegisteredEvent.create("id-1", "anna@unijourney.test", RoleType.PROFESSOR)
            .withPasswordSetupRequired();

        handler.handle(envelope(event));

        verify(links).send("anna@unijourney.test");
    }

    @Test
    void selfRegistrationAlreadyHasItsPassword() {
        handler.handle(envelope(UserRegisteredEvent.create("id-2", "luca@unijourney.test", RoleType.STUDENT)));

        verify(links, never()).send(org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void eventsRecordedBeforeTheFlagAreIgnored() {
        String old = """
            {"eventId":"0b6f1c1e-5a8b-4b8e-9d55-3d1c6a0f2b11","userId":"id-3","username":"old@unijourney.test",
             "role":"PROFESSOR","occurredAt":"2026-12-01T10:00:00Z"}""";

        handler.handle(new DomainEventEnvelope(UserRegisteredEvent.EVENT_TYPE,
            java.util.UUID.fromString("0b6f1c1e-5a8b-4b8e-9d55-3d1c6a0f2b11"), old));

        verify(links, never()).send(org.mockito.ArgumentMatchers.anyString());
    }

    private DomainEventEnvelope envelope(UserRegisteredEvent event) {
        return new DomainEventEnvelope(event.eventType(), event.eventId(), json.writeValueAsString(event));
    }
}
