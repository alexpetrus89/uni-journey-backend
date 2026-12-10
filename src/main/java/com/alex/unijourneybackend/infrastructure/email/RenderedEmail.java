package com.alex.unijourneybackend.infrastructure.email;

import java.util.Objects;

/** A composed e-mail: subject, plain-text body and HTML body (sent as multipart/alternative). */
public record RenderedEmail(String subject, String text, String html) {

    public RenderedEmail {
        Objects.requireNonNull(subject, "subject must not be null");
        Objects.requireNonNull(text, "text must not be null");
    }
}
