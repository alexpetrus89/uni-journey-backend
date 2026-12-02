package com.alex.unijourneybackend.common.events.domain.model;


public interface NotificationMessageEvent extends DomainEvent {

    /**
     * Notification message
     * @return message
     */
    String message();


}