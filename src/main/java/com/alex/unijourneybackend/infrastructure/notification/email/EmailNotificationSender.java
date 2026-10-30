package com.alex.unijourneybackend.infrastructure.notification.email;

import org.springframework.mail.SimpleMailMessage;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.application.port.out.EmailSenderPort;
import com.alex.unijourneybackend.modules.notification.application.port.out.NotificationSender;
import com.alex.unijourneybackend.modules.notification.domain.model.NotificationChannel;

@Component
public class EmailNotificationSender implements NotificationSender {

    private final EmailSenderPort emailSender;

    public EmailNotificationSender(EmailSenderPort emailSender) {
        this.emailSender = emailSender;
    }

    /**
     * Sends an email to the specified recipient with the given subject and body.
     * @param String to
     * @param String subject
     * @param String body
     * @see SimpleMailMessage
     */
    @Override
    public void send(String username, String subject, String message) {
        emailSender.sendEmail(username, subject, message);
    }

    @Override
    public NotificationChannel channel() { return NotificationChannel.EMAIL; }


}
