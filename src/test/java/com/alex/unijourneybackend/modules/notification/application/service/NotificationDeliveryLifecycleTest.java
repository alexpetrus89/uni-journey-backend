package com.alex.unijourneybackend.modules.notification.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.alex.unijourneybackend.modules.notification.application.dto.ClaimedNotificationDelivery;
import com.alex.unijourneybackend.modules.notification.application.dto.NotificationDeliveryResult;
import com.alex.unijourneybackend.modules.notification.application.port.out.EmailNotificationTransport;
import com.alex.unijourneybackend.modules.notification.application.port.out.NotificationDeliveryAttemptRepositoryPort;
import com.alex.unijourneybackend.modules.notification.application.port.out.NotificationDeliveryRepositoryPort;
import com.alex.unijourneybackend.modules.notification.application.port.out.NotificationRecipientResolverPort;
import com.alex.unijourneybackend.modules.notification.application.port.out.NotificationRepositoryPort;
import com.alex.unijourneybackend.modules.notification.application.port.out.WebSocketNotificationTransport;
import com.alex.unijourneybackend.modules.notification.domain.model.Notification;
import com.alex.unijourneybackend.modules.notification.domain.model.NotificationDelivery;
import com.alex.unijourneybackend.modules.notification.domain.model.NotificationDeliveryAttempt;
import com.alex.unijourneybackend.modules.notification.domain.valueobject.NotificationDeliveryStatus;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** Worker + finalization: a push is ACCEPTED when the broker takes it, SKIPPED when the user is offline. */
class NotificationDeliveryLifecycleTest {

    private static final Instant NOW = Instant.parse("2026-12-03T15:00:00Z");
    private static final UUID USER = UUID.randomUUID();

    private final NotificationDeliveryRepositoryPort deliveries = mock(NotificationDeliveryRepositoryPort.class);
    private final NotificationDeliveryAttemptRepositoryPort attempts = mock(NotificationDeliveryAttemptRepositoryPort.class);
    private final NotificationDeliveryClaimService claims = mock(NotificationDeliveryClaimService.class);
    private final EmailNotificationTransport email = mock(EmailNotificationTransport.class);
    private final WebSocketNotificationTransport webSocket = mock(WebSocketNotificationTransport.class);
    private final NotificationRecipientResolverPort recipients = mock(NotificationRecipientResolverPort.class);
    private final NotificationRepositoryPort notifications = mock(NotificationRepositoryPort.class);

    private NotificationDeliveryWorker worker;

    @BeforeEach
    void setUp() {
        var finalization = new NotificationDeliveryFinalizationService(deliveries, attempts, 3, Duration.ofMinutes(1));
        worker = new NotificationDeliveryWorker(claims, finalization, email, webSocket, recipients, notifications, 10);
        when(recipients.resolveUsername(USER)).thenReturn("mario.rossi@example.com");
        when(notifications.findById(1L)).thenReturn(Optional.of(Notification.restore(1L, new UserId(USER), "ACCOUNT_UNLOCKED",
            "Unlocked", UUID.randomUUID().toString(), LocalDateTime.of(2026, 12, 3, 15, 0), LocalDateTime.of(2026, 12, 10, 15, 0), false)));
    }

    private NotificationDelivery claim(NotificationDelivery delivery, int attemptNumber) {
        delivery.startProcessing(NOW);
        NotificationDeliveryAttempt attempt = NotificationDeliveryAttempt.start(UUID.randomUUID(), delivery.getId(), attemptNumber, NOW);
        when(claims.claim(any(), anyInt())).thenReturn(List.of(new ClaimedNotificationDelivery(delivery, attempt)));
        when(deliveries.findByIdForUpdate(delivery.getId())).thenReturn(Optional.of(delivery));
        when(attempts.findById(attempt.getId())).thenReturn(Optional.of(attempt));
        worker.processBatch();
        return delivery;
    }

    private static NotificationDelivery push() {
        return NotificationDelivery.createWebSocket(UUID.randomUUID(), 1L, UUID.randomUUID(), USER, "Account unlocked - UniJourney", "Unlocked", NOW, NOW);
    }

    private static NotificationDelivery mail() {
        return NotificationDelivery.createEmail(UUID.randomUUID(), 1L, UUID.randomUUID(), USER, "mario.rossi@example.com",
            "Account unlocked - UniJourney", "Unlocked", "<p>Unlocked</p>", NOW, NOW);
    }

    @Test
    void aPushToAnOnlineUserIsAcceptedOnceTheBrokerTakesIt() {
        when(webSocket.isConnected("mario.rossi@example.com")).thenReturn(true);

        NotificationDelivery delivery = claim(push(), 1);

        verify(webSocket).send(anyString(), anyString(), any());
        assertThat(delivery.getStatus()).isEqualTo(NotificationDeliveryStatus.ACCEPTED);
        assertThat(delivery.getAcceptedAt()).isNotNull();
    }

    @Test
    void aPushToAnOfflineUserIsSkippedAndNeverRetried() {
        when(webSocket.isConnected("mario.rossi@example.com")).thenReturn(false);

        NotificationDelivery delivery = claim(push(), 1);

        verify(webSocket, never()).send(anyString(), anyString(), any());
        assertThat(delivery.getStatus()).isEqualTo(NotificationDeliveryStatus.SKIPPED);
        assertThat(delivery.getStatus().isTerminal()).isTrue();
        assertThat(delivery.getLastError()).isEqualTo(NotificationDeliveryWorker.OFFLINE);
    }

    @Test
    void anEmailIsAcceptedOnceTheSmtpServerTakesIt() {
        NotificationDelivery delivery = claim(mail(), 1);

        ArgumentCaptor<String> subject = ArgumentCaptor.forClass(String.class);
        verify(email).send(anyString(), subject.capture(), eq("Unlocked"), eq("<p>Unlocked</p>"));
        assertThat(subject.getValue()).isEqualTo("Account unlocked - UniJourney");
        assertThat(delivery.getStatus()).isEqualTo(NotificationDeliveryStatus.ACCEPTED);
    }

    @Test
    void aFailingTransportIsRetriedThenFails() {
        doThrow(new IllegalStateException("SMTP down")).when(email).send(anyString(), anyString(), anyString(), anyString());

        assertThat(claim(mail(), 1).getStatus()).isEqualTo(NotificationDeliveryStatus.PENDING);
        assertThat(claim(mail(), 3).getStatus()).isEqualTo(NotificationDeliveryStatus.FAILED);
    }

    @Test
    void anEmailCanNeverBeSkipped() {
        NotificationDelivery delivery = mail();
        delivery.startProcessing(NOW);

        assertThatThrownBy(() -> delivery.markSkipped("offline")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void aSkippedResultNeedsAReason() {
        assertThatThrownBy(() -> NotificationDeliveryResult.skipped(" ")).isInstanceOf(IllegalArgumentException.class);
    }
}
