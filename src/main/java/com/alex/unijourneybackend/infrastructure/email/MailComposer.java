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

import com.alex.unijourneybackend.modules.institution.application.api.InstitutionDirectory;
import com.alex.unijourneybackend.modules.institution.application.api.InstitutionProfile;

/**
 * The single place where e-mails are composed: subject from {@code mail.<template>.subject} (or
 * the {@code subject} entry of the model, for notifications), HTML and plain-text bodies from the
 * two templates with the same name. Every template also gets {@code appUrl}, {@code subject} and
 * {@code institution}: name, colour, contacts and language are those of the university.
 */
@Component
public class MailComposer {

    private final ITemplateEngine engine;
    private final MessageSource messages;
    private final String appUrl;
    private final InstitutionDirectory institutions;

    public MailComposer(
        @Qualifier("mailTemplateEngine") ITemplateEngine engine,
        @Qualifier("mailMessageSource") MessageSource messages,
        @Value("${app.frontend.base-url}") String appUrl,
        InstitutionDirectory institutions
    ) {
        this.engine = engine;
        this.messages = messages;
        this.appUrl = appUrl;
        this.institutions = institutions;
    }

    /** The language of every e-mail and notification: that of the university, since nobody has chosen their own. */
    public Locale locale() {
        return institutions.current().locale();
    }

    public RenderedEmail compose(String template, Map<String, Object> model) {
        Objects.requireNonNull(template, "template must not be null");
        Map<String, Object> variables = new HashMap<>(Objects.requireNonNull(model, "model must not be null"));
        InstitutionProfile institution = institutions.current();
        Locale locale = institution.locale();
        String subject = variables.get("subject") instanceof String given
            ? given
            : messages.getMessage("mail." + template + ".subject", null, locale);
        variables.put("subject", subject);
        variables.putIfAbsent("appUrl", appUrl);
        variables.put("institution", institution);

        Context context = new Context(locale, variables);
        String html = engine.process("html/" + template, context);
        String text = engine.process("text/" + template, context);
        return new RenderedEmail(subject, text.strip() + "\n", html);
    }
}
