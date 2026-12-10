package com.alex.unijourneybackend.infrastructure.email;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Component;
import org.thymeleaf.ITemplateEngine;
import org.thymeleaf.context.Context;

/**
 * The single place where e-mails are composed: subject from {@code mail.<template>.subject} (or
 * the {@code subject} entry of the model, for notifications), HTML and plain-text bodies from the
 * two templates with the same name. Every template also gets {@code appUrl} and {@code subject}.
 */
@Component
public class MailComposer {

    /** The e-mails are in English; one place to change when other languages arrive. */
    public static final Locale LOCALE = Locale.ENGLISH;

    private final ITemplateEngine engine;
    private final MessageSource messages;
    private final String appUrl;

    public MailComposer(
        @Qualifier("mailTemplateEngine") ITemplateEngine engine,
        @Qualifier("mailMessageSource") MessageSource messages,
        @Value("${app.frontend.base-url}") String appUrl
    ) {
        this.engine = engine;
        this.messages = messages;
        this.appUrl = appUrl;
    }

    public RenderedEmail compose(String template, Map<String, Object> model) {
        Objects.requireNonNull(template, "template must not be null");
        Map<String, Object> variables = new HashMap<>(Objects.requireNonNull(model, "model must not be null"));
        String subject = variables.get("subject") instanceof String given
            ? given
            : messages.getMessage("mail." + template + ".subject", null, LOCALE);
        variables.put("subject", subject);
        variables.putIfAbsent("appUrl", appUrl);

        Context context = new Context(LOCALE, variables);
        String html = engine.process("html/" + template, context);
        String text = engine.process("text/" + template, context);
        return new RenderedEmail(subject, text.strip() + "\n", html);
    }
}
