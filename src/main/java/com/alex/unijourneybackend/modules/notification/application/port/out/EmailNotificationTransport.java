package com.alex.unijourneybackend.modules.notification.application.port.out;

public interface EmailNotificationTransport {

    /**
     * Hands the e-mail to the SMTP server; throws when it can't, so that the delivery is retried.
     * @param html HTML alternative of {@code text}; null sends plain text only
     */
    void send(String recipient, String subject, String text, String html);
}
