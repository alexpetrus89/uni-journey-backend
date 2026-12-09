package com.alex.unijourneybackend.modules.notification.web.mapper;

import org.mapstruct.Mapper;

import com.alex.unijourneybackend.common.application.mapping.UniJourneyMapperConfig;
import com.alex.unijourneybackend.modules.notification.domain.model.Notification;
import com.alex.unijourneybackend.modules.notification.web.dto.NotificationDto;

@Mapper(config = UniJourneyMapperConfig.class)
public interface NotificationDtoMapper {

    NotificationDto toDto(Notification notification);
}
