package com.alex.unijourneybackend.modules.notification.infrastructure.delivery;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.alex.unijourneybackend.modules.notification.application.port.out.NotificationRepositoryPort;
import com.alex.unijourneybackend.modules.notification.application.port.out.NotificationSender;
import com.alex.unijourneybackend.modules.notification.domain.model.Notification;
import com.alex.unijourneybackend.modules.notification.domain.model.NotificationChannel;
import com.alex.unijourneybackend.modules.notification.web.dto.NotificationDto;
import com.alex.unijourneybackend.modules.notification.web.mapper.NotificationDtoMapper;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

@Service
public class NotificationDeliveryService {

    private static final Logger log = LoggerFactory.getLogger(NotificationDeliveryService.class);

    private final ObjectMapper mapper;
    private final Map<NotificationChannel, NotificationSender> senders;
    private final NotificationRepositoryPort port;
    private final Clock clock;

    public NotificationDeliveryService(
        ObjectMapper mapper,
        List<NotificationSender> senders,
        NotificationRepositoryPort port,
        Clock clock
    ) {
        this.mapper = mapper;
        this.senders = senders
            .stream()
            .collect(Collectors.toMap(sender -> sender.channel(), sender -> sender));
        this.port = port;
        this.clock = clock;
    }

    /**
     * Persiste la notifica e, se non è un duplicato, invia i canali richiesti.
     * @return true se la notifica è stata effettivamente creata (non un duplicato)
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean deliver(
        User recipient,
        String type,
        String message,
        String eventKey,
        int expiresInDays,
        boolean sendEmail,
        boolean sendWebSocket
    ) {

        Notification notification = Notification.create(recipient.getId(), type, message, eventKey, expiresInDays, LocalDateTime.now(clock));

        Optional<Notification> saved = port.saveIfNew(Objects.requireNonNull(notification, "Notification cannot be null"));
        if (saved.isEmpty()) {
            log.info("Duplicate event ignored (idempotency): type={} key={} user={}", type, eventKey, recipient.getUsername());
            // già processato per questo utente: niente email né websocket
            return false;
        }

        Set<NotificationChannel> channels = NotificationChannel.selected(sendEmail, sendWebSocket);

        if (channels.contains(NotificationChannel.WEB_SOCKET))
            afterCommit(() -> sendSafely(
                NotificationChannel.WEB_SOCKET,
                recipient.getUsername(),
                type,
                () -> toJson(NotificationDtoMapper.toDto(saved.get()))
            ));

        if (channels.contains(NotificationChannel.EMAIL))
            afterCommit(() -> sendSafely(NotificationChannel.EMAIL, recipient.getUsername(), formatNotificationType(type), () -> message));

        return true;
    }

    /** Invio diretto senza persistenza (es. conferma di cancellazione account). */
    public void sendWithoutPersisting(String username, NotificationChannel channel, String type, String message) {
        String subject = channel == NotificationChannel.EMAIL ? formatNotificationType(type) : type;
        sendSafely(channel, username, subject, () -> message);
    }

    private void sendSafely(NotificationChannel channel, String username, String subject, Supplier<String> body) {
        NotificationSender sender = senders.get(channel);
        if (sender == null) {
            log.warn("No sender registered for channel {}", channel);
            return;
        }
        try {
            sender.send(username, subject, body.get());
        } catch (Exception e) {
            // non rilancio: un canale che fallisce non deve far fallire gli altri né il commit della notifica
            log.error("{} delivery failed for subject={} user={}: {}", channel, subject, username, e.getMessage());
        }
    }

    private String toJson(NotificationDto dto) {
        try {
            return mapper.writeValueAsString(dto);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize notification dto", e);
        }
    }

    private String formatNotificationType(String value) {
        if (value == null || value.isBlank()) return value;

        String result = Arrays.stream(value.split("_"))
            .filter(word -> !word.isBlank())
            .map(word -> word.toLowerCase(Locale.ROOT))
            .collect(Collectors.joining(" "));

        return result.isEmpty()
            ? result
            : Character.toUpperCase(result.charAt(0)) + result.substring(1) + ".";
    }


    private void afterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCommit() { action.run(); }
            });
        } else {
            action.run();
        }
    }


}