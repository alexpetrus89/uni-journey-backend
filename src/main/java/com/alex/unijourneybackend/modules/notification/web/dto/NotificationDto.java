package com.alex.unijourneybackend.modules.notification.web.dto;

import java.time.LocalDateTime;



public record NotificationDto(
    Long id,
    String type,
    String message,
    LocalDateTime createdAt,
    LocalDateTime expiresAt,
    boolean read
) {}

