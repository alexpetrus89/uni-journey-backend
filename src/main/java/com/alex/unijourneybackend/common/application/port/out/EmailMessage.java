package com.alex.unijourneybackend.common.application.port.out;

import java.util.Map;
import java.util.Objects;

/**
 * An e-mail described by data only: the template ({@code templates/mail/html/<template>.html} and
 * {@code templates/mail/text/<template>.txt}) and the values it shows. Subject and wording live in
 * {@code mail/messages.properties} ({@code mail.<template>.subject}), never in the caller.
 */
public record EmailMessage(String to, String template, Map<String, Object> model) {

    public EmailMessage {
        if (to == null || to.isBlank()) throw new IllegalArgumentException("to must not be blank");
        if (template == null || template.isBlank()) throw new IllegalArgumentException("template must not be blank");
        model = Map.copyOf(Objects.requireNonNull(model, "model must not be null"));
    }

    /** {@link #model} values must not be null: leave out what the template treats as optional. */
    public static EmailMessage of(String to, String template, Map<String, Object> model) {
        return new EmailMessage(to, template, model);
    }
}
