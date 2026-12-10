package com.alex.unijourneybackend.infrastructure.notification.email;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.infrastructure.email.MailDelivery;
import com.alex.unijourneybackend.infrastructure.email.RenderedEmail;
import com.alex.unijourneybackend.modules.notification.application.port.out.EmailNotificationTransport;

/** Sends an e-mail notification already composed when it was created (subject, text, HTML). */
@Component
public class SmtpNotificationTransportAdapter implements EmailNotificationTransport {

    private final MailDelivery delivery;

    public SmtpNotificationTransportAdapter(MailDelivery delivery) {
        this.delivery = delivery;
    }

    @Override
    public void send(String recipient, String subject, String text, String html) {
        delivery.deliver(recipient, new RenderedEmail(subject, text, html));
    }
}
