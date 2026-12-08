package com.alex.unijourneybackend.common.application.port.out;

import org.springframework.mail.SimpleMailMessage;

public interface EmailSenderPort {

    /**
     * Sends an email to the specified recipient with the given subject and body.
     * @param String to
     * @param String subject
     * @param String body
     * @see SimpleMailMessage
     */
    void sendEmail(String to, String subject, String body);


}
