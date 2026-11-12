package com.alex.unijourneybackend.modules.notification.domain.event;

import com.alex.unijourneybackend.common.events.domain.model.DomainEvent;

public interface NotificationMessageEvent extends DomainEvent {

    /**
     * Notification message
     * @return message
     */
    String message();


}