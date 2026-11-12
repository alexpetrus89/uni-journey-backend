package com.alex.unijourneybackend.modules.notification.application.dto;

import java.time.LocalDateTime;

public record NotificationMessageContent(
    Long id,
    String type,
    String message,
    LocalDateTime createdAt,
    LocalDateTime expiresAt,
    boolean read
) {}