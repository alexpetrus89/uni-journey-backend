
package com.alex.unijourneybackend.modules.notification.application.service;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.modules.notification.application.dto.ClaimedNotificationDelivery;
import com.alex.unijourneybackend.modules.notification.application.dto.NotificationDeliveryMessage;
import com.alex.unijourneybackend.modules.notification.application.dto.NotificationDeliveryResult;
import com.alex.unijourneybackend.modules.notification.application.dto.NotificationMessageContent;
import com.alex.unijourneybackend.modules.notification.application.port.out.EmailNotificationTransport;
import com.alex.unijourneybackend.modules.notification.application.port.out.NotificationRecipientResolverPort;
import com.alex.unijourneybackend.modules.notification.application.port.out.NotificationRepositoryPort;
import com.alex.unijourneybackend.modules.notification.application.port.out.WebSocketNotificationTransport;
import com.alex.unijourneybackend.modules.notification.domain.model.Notification;
import com.alex.unijourneybackend.modules.notification.domain.model.NotificationChannel;
import com.alex.unijourneybackend.modules.notification.domain.model.NotificationDelivery;

@Service
public class NotificationDeliveryWorker {

    static final String OFFLINE = "Recipient offline: the notification is in their list at the next sign-in";

    private final NotificationDeliveryClaimService claimService;
    private final NotificationDeliveryFinalizationService finalizationService;

    private final EmailNotificationTransport emailTransport;
    private final WebSocketNotificationTransport webSocketTransport;

    private final NotificationRecipientResolverPort recipientResolver;
    private final NotificationRepositoryPort notificationRepository;

    private final int batchSize;

    public NotificationDeliveryWorker(
        NotificationDeliveryClaimService claimService,
        NotificationDeliveryFinalizationService finalizationService,
        EmailNotificationTransport emailTransport,
        WebSocketNotificationTransport webSocketTransport,
        NotificationRecipientResolverPort recipientResolver,
        NotificationRepositoryPort notificationRepository,
        @Value("${app.notification.delivery.batch-size:50}") int batchSize
    ) {
        this.claimService = Objects.requireNonNull(claimService);
        this.finalizationService = Objects.requireNonNull(finalizationService);
        this.emailTransport = Objects.requireNonNull(emailTransport);
        this.webSocketTransport = Objects.requireNonNull(webSocketTransport);
        this.recipientResolver = Objects.requireNonNull(recipientResolver);
        this.notificationRepository = Objects.requireNonNull(notificationRepository);

        if (batchSize <= 0)
            throw new IllegalArgumentException("Batch size must be greater than zero");

        this.batchSize = batchSize;
    }

    public int processBatch() {
        Instant now = Instant.now();

        List<ClaimedNotificationDelivery> claimed = claimService.claim(now, batchSize);

        claimed.forEach(this::process);

        return claimed.size();
    }

    private void process(ClaimedNotificationDelivery item) {
        var delivery = item.delivery();
        var attempt = item.attempt();

        NotificationDeliveryResult result;

        try {
            result = dispatch(delivery);

        } catch (Exception exception) {
            result = NotificationDeliveryResult.failure(exception.getClass().getSimpleName(), resolveErrorMessage(exception));
        }

        finalizationService.finalizeAttempt(delivery.getId(), attempt.getId(), result, Instant.now());
    }

    private NotificationDeliveryResult dispatch(NotificationDelivery delivery) {

        if (delivery.getChannel() == NotificationChannel.EMAIL) {
            sendEmail(delivery);
            return NotificationDeliveryResult.success(null);
        }

        if (delivery.getChannel() == NotificationChannel.WEB_SOCKET)
            return sendWebSocket(delivery);

        throw new IllegalStateException("Unsupported notification channel: " + delivery.getChannel());
    }

    private void sendEmail(NotificationDelivery delivery) {
        emailTransport.send(delivery.getRecipientEmail(), delivery.getSubject(), delivery.getMessage(), delivery.getHtmlBody());
    }

    /**
     * Pushes to the recipient's open sessions. Offline: nothing is sent and nothing is retried,
     * because the notification is stored and the frontend loads the list at sign-in.
     */
    private NotificationDeliveryResult sendWebSocket(NotificationDelivery delivery) {
        if (delivery.getNotificationId() == null) {
            throw new IllegalStateException("WebSocket delivery requires an associated notification");
        }

        Notification notification = notificationRepository
            .findById(Objects.requireNonNull(delivery.getNotificationId(), "Notification ID cannot be null"))
            .orElseThrow(() -> new IllegalStateException("Notification not found: " + delivery.getNotificationId()));

        String username = recipientResolver.resolveUsername(delivery.getRecipientUserId());

        if (!webSocketTransport.isConnected(username))
            return NotificationDeliveryResult.skipped(OFFLINE);

        NotificationMessageContent content = new NotificationMessageContent(
            notification.getId(),
            notification.getType(),
            delivery.getMessage(),
            notification.getCreatedAt(),
            notification.getExpiresAt(),
            notification.isRead()
        );

        NotificationDeliveryMessage message = new NotificationDeliveryMessage(
            delivery.getId(),
            content
        );

        webSocketTransport.send(
            username,
            notification.getType(),
            message
        );
        return NotificationDeliveryResult.success(null);
    }

    private String resolveErrorMessage(Exception exception) {
        String message = exception.getMessage();

        if (message == null || message.isBlank())
            return exception.getClass().getSimpleName();

        return message;
    }


}
