package com.alex.unijourneybackend.modules.notification.domain.model;

import java.time.LocalDateTime;
import java.util.Objects;

import com.alex.unijourneybackend.common.validation.guard.Guard;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

public final class Notification {

    private final Long id; // null finché non è persistita
    private final UserId userId; // il destinatario, per id: User è un altro aggregato
    private final String type;
    private final String message;
    private final String eventKey; // chiave dell'evento: rende la consegna idempotente per utente
    private final LocalDateTime createdAt;
    private final LocalDateTime expiresAt;
    private boolean read;

    private Notification(
        Long id,
        UserId userId,
        String type,
        String message,
        String eventKey,
        LocalDateTime createdAt,
        LocalDateTime expiresAt,
        boolean read
    ) {
        this.id = id;
        this.userId = Objects.requireNonNull(userId, "userId must not be null");
        this.type = Objects.requireNonNull(type, "type must not be null");
        this.message = Objects.requireNonNull(message, "message must not be null");
        this.eventKey = Objects.requireNonNull(eventKey, "eventKey must not be null");
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
        this.read = read;
    }

    public static Notification create(
        UserId userId,
        String type,
        String message,
        String eventKey,
        int expiresInDays, LocalDateTime now
    ) {
        Guard.isTrue(expiresInDays > 0, "expiresInDays must be positive");
        Objects.requireNonNull(now, "now must not be null");
        return new Notification(null, userId, type, message, eventKey, now, now.plusDays(expiresInDays), false);
    }

    public static Notification restore(
        Long id,
        UserId userId,
        String type,
        String message,
        String eventKey,
        LocalDateTime createdAt,
        LocalDateTime expiresAt,
        boolean read
    ) {
        return new Notification(id, userId, type, message, eventKey, createdAt, expiresAt, read);
    }

    public boolean belongsTo(UserId user) { return userId.equals(user); }
    public boolean isExpired(LocalDateTime now) { return expiresAt != null && !expiresAt.isAfter(now); }
    public boolean isActive(LocalDateTime now) { return !read && !isExpired(now); }

    public void markAsRead() { this.read = true; }
    public void markAsUnread() { this.read = false; }

    public Long getId() { return id; }
    public UserId getUserId() { return userId; }
    public String getType() { return type; }
    public String getMessage() { return message; }
    public String getEventKey() { return eventKey; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getExpiresAt() { return expiresAt; }
    public boolean isRead() { return read; }

    @Override public boolean equals(Object o) {
        return this == o || (o instanceof Notification n && id != null && id.equals(n.id));
    }
    @Override public int hashCode() { return Objects.hashCode(id); }


}