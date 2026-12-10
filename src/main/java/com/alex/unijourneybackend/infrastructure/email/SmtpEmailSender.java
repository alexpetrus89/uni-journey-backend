package com.alex.unijourneybackend.infrastructure.email;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.port.out.EmailMessage;
import com.alex.unijourneybackend.common.application.port.out.EmailSenderPort;

/** Direct e-mails (one-time links): composed from the templates and sent on the mail executor. */
@Service
public class SmtpEmailSender implements EmailSenderPort {

    private final MailComposer composer;
    private final MailDelivery delivery;

    public SmtpEmailSender(MailComposer composer, MailDelivery delivery) {
        this.composer = composer;
        this.delivery = delivery;
    }

    @Override
    @Async("mailExecutor")
    public void send(EmailMessage email) {
        // a failure ends up in the log of the async executor: there is no retry for these e-mails
        delivery.deliver(email.to(), composer.compose(email.template(), email.model()));
    }
}
