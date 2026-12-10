package com.alex.unijourneybackend.modules.notification.application.dto;

import java.util.Objects;

/**
 * A notification composed in every form it is delivered in.
 *
 * @param subject   e-mail subject
 * @param text      short text of the in-app list and of the WebSocket push
 * @param emailText plain-text body of the e-mail
 * @param emailHtml HTML body of the e-mail
 */
public record RenderedNotification(String subject, String text, String emailText, String emailHtml) {

    public RenderedNotification {
        Objects.requireNonNull(subject, "subject must not be null");
        Objects.requireNonNull(text, "text must not be null");
        Objects.requireNonNull(emailText, "emailText must not be null");
        Objects.requireNonNull(emailHtml, "emailHtml must not be null");
    }
}
