package com.alex.unijourneybackend.modules.notification.web.mapper;

import com.alex.unijourneybackend.modules.notification.domain.model.Notification;
import com.alex.unijourneybackend.modules.notification.web.dto.NotificationDto;

public final class NotificationDtoMapper {

    private NotificationDtoMapper() {}

    public static NotificationDto toDto(Notification notification) {
        if (notification == null) return null;
        return new NotificationDto(
            notification.getId(),
            notification.getType(),
            notification.getMessage(),
            notification.getCreatedAt(),
            notification.getExpiresAt(),
            notification.isRead()
        );
    }


}
