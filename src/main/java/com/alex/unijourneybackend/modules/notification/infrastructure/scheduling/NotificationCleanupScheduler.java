package com.alex.unijourneybackend.modules.notification.infrastructure.scheduling;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.notification.application.service.NotificationService;

@Component
public class NotificationCleanupScheduler {

    private static final Logger log = LoggerFactory.getLogger(NotificationCleanupScheduler.class);

    private final NotificationService service;

    public NotificationCleanupScheduler(NotificationService service) { this.service = service; }

    /** Ogni notte alle 2:00 (fuso orario del server). */
    @Scheduled(cron = "0 0 2 * * ?")
    public void cleanExpiredNotifications() {
        int deleted = service.cleanExpiredNotifications();
        log.info("Deleted {} expired notifications", deleted);
    }


}