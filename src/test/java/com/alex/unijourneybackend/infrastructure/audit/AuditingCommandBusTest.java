package com.alex.unijourneybackend.infrastructure.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.alex.unijourneybackend.common.application.audit.AuditOutcome;
import com.alex.unijourneybackend.common.application.audit.AuditRecord;
import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.AuditTrail;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.domain.exception.SelfActionForbiddenException;

class AuditingCommandBusTest {

    private static final Instant NOW = Instant.parse("2026-12-07T10:00:00Z");

    record UnlockSomethingCommand(String id) implements Command<String>, Audited {
        @Override
        public AuditTarget auditTarget() {
            return AuditTarget.of("ACCOUNT", id);
        }

        @Override
        public Map<String, String> auditDetails() {
            return Map.of("why", "test");
        }
    }

    record ReadSomethingCommand() implements Command<String> {}

    private final CommandBus delegate = mock(CommandBus.class);
    private final AuditTrail trail = mock(AuditTrail.class);
    private final AuditingCommandBus bus = new AuditingCommandBus(delegate, trail, Clock.fixed(NOW, ZoneOffset.UTC));

    @BeforeEach
    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
        RequestContextHolder.resetRequestAttributes();
    }

    private void signIn(String username, String role) {
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
            username, null, List.of(new SimpleGrantedAuthority("ROLE_" + role))));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("203.0.113.7");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    private AuditRecord recorded() {
        ArgumentCaptor<AuditRecord> captor = ArgumentCaptor.forClass(AuditRecord.class);
        verify(trail).append(captor.capture());
        return captor.getValue();
    }

    @Test
    void aSuccessfulAuditedCommandRecordsWhoWhatWhereAndWhen() {
        signIn("admin@example.com", "ADMIN");
        when(delegate.dispatch(any())).thenReturn("done");

        assertThat(bus.dispatch(new UnlockSomethingCommand("42"))).isEqualTo("done");

        AuditRecord entry = recorded();
        assertThat(entry.occurredAt()).isEqualTo(NOW);
        assertThat(entry.actor()).isEqualTo("admin@example.com");
        assertThat(entry.actorRole()).isEqualTo("ADMIN");
        assertThat(entry.action()).isEqualTo("UNLOCK_SOMETHING");
        assertThat(entry.target()).isEqualTo(new AuditTarget("ACCOUNT", "42"));
        assertThat(entry.outcome()).isEqualTo(AuditOutcome.SUCCESS);
        assertThat(entry.clientIp()).isEqualTo("203.0.113.7");
        assertThat(entry.details()).containsEntry("why", "test");
    }

    @Test
    void aRefusedCommandIsRecordedWithItsErrorCodeAndStillFails() {
        signIn("admin@example.com", "ADMIN");
        when(delegate.dispatch(any())).thenThrow(new SelfActionForbiddenException());

        assertThatThrownBy(() -> bus.dispatch(new UnlockSomethingCommand("42"))).isInstanceOf(SelfActionForbiddenException.class);

        AuditRecord entry = recorded();
        assertThat(entry.outcome()).isEqualTo(AuditOutcome.FAILURE);
        assertThat(entry.errorCode()).isEqualTo("SELF_ACTION_FORBIDDEN");
    }

    @Test
    void anAnonymousCallerIsRecordedWithoutActor() {
        when(delegate.dispatch(any())).thenReturn("done");

        bus.dispatch(new UnlockSomethingCommand("42"));

        assertThat(recorded().actor()).isNull();
    }

    @Test
    void commandsThatAreNotAuditedLeaveNoRecord() {
        bus.dispatch(new ReadSomethingCommand());

        verifyNoInteractions(trail);
    }

    @Test
    void aFailingAuditWriteNeverBreaksTheUseCase() {
        when(delegate.dispatch(any())).thenReturn("done");
        doThrow(new IllegalStateException("db down")).when(trail).append(any());

        assertThat(bus.dispatch(new UnlockSomethingCommand("42"))).isEqualTo("done");
    }
}
