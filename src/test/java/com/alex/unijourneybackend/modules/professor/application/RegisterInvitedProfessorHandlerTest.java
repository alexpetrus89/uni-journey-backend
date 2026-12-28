package com.alex.unijourneybackend.modules.professor.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.common.domain.exception.InvalidInvitationException;
import com.alex.unijourneybackend.modules.professor.application.command.register.RegisterInvitedProfessorCommand;
import com.alex.unijourneybackend.modules.professor.application.command.register.RegisterInvitedProfessorHandler;
import com.alex.unijourneybackend.modules.professor.application.command.register.RegisterProfessorCommand;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorInvitationRepositoryPort;
import com.alex.unijourneybackend.modules.professor.application.service.ProfessorRegister;
import com.alex.unijourneybackend.modules.professor.domain.model.ProfessorInvitation;
import com.alex.unijourneybackend.modules.professor.domain.service.ProfessorInvitationCodes;
import com.alex.unijourneybackend.modules.user.application.readmodel.RegistrationResult;

class RegisterInvitedProfessorHandlerTest {

    private static final Instant NOW = Instant.parse("2026-11-30T12:00:00Z");
    private static final String CODE = "ABCD-EFGH-JKMN";

    /** Porta in memoria: basta a verificare consumo e salvataggio. */
    static class InMemoryInvitations implements ProfessorInvitationRepositoryPort {
        final Map<String, ProfessorInvitation> byHash = new HashMap<>();
        @Override public void save(ProfessorInvitation invitation) { byHash.put(invitation.codeHash(), invitation); }
        @Override public Optional<ProfessorInvitation> findByCodeHash(String codeHash) { return Optional.ofNullable(byHash.get(codeHash)); }
        @Override public Optional<ProfessorInvitation> findByCodeHashForUpdate(String codeHash) { return Optional.ofNullable(byHash.get(codeHash)); }
    }

    private final InMemoryInvitations invitations = new InMemoryInvitations();
    private final ProfessorRegister register = mock(ProfessorRegister.class);
    private RegisterInvitedProfessorHandler handler;

    @BeforeEach
    void setUp() {
        handler = new RegisterInvitedProfessorHandler(invitations, register, Clock.fixed(NOW, ZoneOffset.UTC));
        invitations.save(ProfessorInvitation.issue(ProfessorInvitationCodes.hash(CODE), "prof@uni.it", "admin@uni.it",
            NOW.minusSeconds(60), Duration.ofDays(7)));
    }

    private static RegisterInvitedProfessorCommand command(String email, String code) {
        RegisterProfessorCommand registration = new RegisterProfessorCommand(email, "Secret#2026", "Secret#2026",
            "Anna", "Bianchi", LocalDate.of(1980, 5, 1), "BNCNNA80E41H501X", "Via Roma 1", "Roma", "IT", "00100",
            "+393331234567");
        return new RegisterInvitedProfessorCommand(registration, code);
    }

    @Test
    void validInvitationIsConsumedAndProfessorCreated() {
        RegistrationResult expected = new RegistrationResult("id-1", "prof@uni.it", "PROFESSOR", "Registration successful", "PRF00001");
        when(register.register(any())).thenReturn(expected);

        assertThat(handler.handle(command("prof@uni.it", "abcd efgh jkmn"))).isSameAs(expected);
        assertThat(invitations.byHash.get(ProfessorInvitationCodes.hash(CODE)).usedAt()).isEqualTo(NOW);
    }

    @Test
    void unknownCodeIsRejectedWithoutCreatingTheProfessor() {
        assertThatThrownBy(() -> handler.handle(command("prof@uni.it", "ZZZZ-ZZZZ-ZZZZ")))
            .isInstanceOf(InvalidInvitationException.class);
        verify(register, never()).register(any());
    }

    @Test
    void codeIssuedForAnotherEmailIsRejected() {
        assertThatThrownBy(() -> handler.handle(command("intruder@uni.it", CODE)))
            .isInstanceOf(InvalidInvitationException.class);
        verify(register, never()).register(any());
    }
}
