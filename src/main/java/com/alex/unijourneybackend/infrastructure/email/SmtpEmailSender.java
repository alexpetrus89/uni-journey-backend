package com.alex.unijourneybackend.infrastructure.email;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.port.out.EmailSenderPort;


@Service
public class SmtpEmailSender implements EmailSenderPort {

    // instance variables
    private final JavaMailSender sender;
    private final String from;

    // autowired - dependency injection - constructor
    public SmtpEmailSender(JavaMailSender sender, @Value("${app.email.from}") String from) {
        this.sender = sender;
        this.from = from;
    }


    /**
     * Sends an email to the specified recipient with the given subject and body.
     * @param String to
     * @param String subject
     * @param String body
     * @see SimpleMailMessage
     */
    @Override
    @Async("mailExecutor")
    public void sendEmail(String to, String subject, String body) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to);
        message.setSubject(subject);
        message.setText(body);
        // un errore finisce nel log del thread asincrono
        sender.send(message);
    }


}
