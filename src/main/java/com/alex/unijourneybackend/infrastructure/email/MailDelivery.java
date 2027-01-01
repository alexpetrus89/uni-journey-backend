package com.alex.unijourneybackend.infrastructure.email;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.institution.application.api.InstitutionDirectory;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

/**
 * Hands a composed e-mail to the SMTP server, synchronously: a failure is thrown to the caller
 * (the notification worker retries it). Plain text + HTML as multipart/alternative, so every
 * client shows one of the two. The sender's name is the short name of the university.
 */
@Component
public class MailDelivery {

    private final JavaMailSender sender;
    private final String from;
    private final InstitutionDirectory institutions;

    public MailDelivery(JavaMailSender sender, @Value("${app.email.from}") String from, InstitutionDirectory institutions) {
        this.sender = sender;
        this.from = from;
        this.institutions = institutions;
    }

    public void deliver(String to, RenderedEmail email) {
        MimeMessage message = sender.createMimeMessage();
        try {
            boolean multipart = email.html() != null;
            MimeMessageHelper helper = new MimeMessageHelper(message, multipart, StandardCharsets.UTF_8.name());
            helper.setFrom(from, institutions.current().shortName());
            helper.setTo(to);
            helper.setSubject(email.subject());
            if (multipart) helper.setText(email.text(), email.html());
            else helper.setText(email.text());
        } catch (MessagingException | UnsupportedEncodingException ex) {
            throw new MailPreparationException("Could not build the e-mail", ex);
        }
        sender.send(message);
    }
}
