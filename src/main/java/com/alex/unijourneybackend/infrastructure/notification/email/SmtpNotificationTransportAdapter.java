
package com.alex.unijourneybackend.infrastructure.notification.email;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.notification.application.port.out.EmailNotificationTransport;

@Component
public class SmtpNotificationTransportAdapter implements EmailNotificationTransport {

    private final JavaMailSender mailSender;
    private final String from;

    public SmtpNotificationTransportAdapter(
        JavaMailSender mailSender,
        @Value("${app.email.from}") String from
    ) {
        this.mailSender = mailSender;
        this.from = from;
    }

    @Override
    public void send(String recipient, String subject, String message) {

        SimpleMailMessage mail = new SimpleMailMessage();
        mail.setFrom(from);
        mail.setTo(recipient);
        mail.setSubject(subject);
        mail.setText(message);
        mailSender.send(mail);
    }


}
