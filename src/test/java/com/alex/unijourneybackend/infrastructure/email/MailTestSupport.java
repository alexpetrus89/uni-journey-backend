package com.alex.unijourneybackend.infrastructure.email;

import org.springframework.context.MessageSource;
import org.thymeleaf.spring6.SpringTemplateEngine;

import com.alex.unijourneybackend.modules.institution.InstitutionFixtures;
import com.alex.unijourneybackend.modules.institution.domain.model.Language;

/** The real mail engine and messages, without a Spring context. */
public final class MailTestSupport {

    public static final String APP_URL = "https://uni.example";

    private MailTestSupport() {}

    public static MessageSource messages() {
        return new MailTemplateConfig().mailMessageSource();
    }

    public static MailComposer composer(MessageSource messages) {
        return composer(messages, Language.EN);
    }

    public static MailComposer composer(MessageSource messages, Language language) {
        SpringTemplateEngine engine = new MailTemplateConfig().mailTemplateEngine(messages);
        return new MailComposer(engine, messages, APP_URL, InstitutionFixtures.directory(language));
    }
}
