package com.alex.unijourneybackend.modules.notification.infrastructure.scheduling;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.notification.application.service.NotificationDeliveryWorker;

@Component
public class NotificationDeliveryScheduler {

    private static final Logger log = LoggerFactory.getLogger(NotificationDeliveryScheduler.class);
    private final NotificationDeliveryWorker worker;

    public NotificationDeliveryScheduler(NotificationDeliveryWorker worker) { this.worker = worker; }

    @Scheduled(fixedDelayString = "${app.notification.delivery.poll-interval:PT5S}")
    public void run() {
        try {
            int processed = worker.processBatch();
            if (processed > 0) log.debug("Processed {} notification deliveries", processed);
        } catch (RuntimeException e) {
            log.error("Notification delivery batch failed", e);
        }
    }


}