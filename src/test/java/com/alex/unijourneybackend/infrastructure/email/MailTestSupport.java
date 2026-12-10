package com.alex.unijourneybackend.infrastructure.email;

import org.springframework.context.MessageSource;
import org.thymeleaf.spring6.SpringTemplateEngine;

/** The real mail engine and messages, without a Spring context. */
public final class MailTestSupport {

    public static final String APP_URL = "https://uni.example";

    private MailTestSupport() {}

    public static MessageSource messages() {
        return new MailTemplateConfig().mailMessageSource();
    }

    public static MailComposer composer(MessageSource messages) {
        SpringTemplateEngine engine = new MailTemplateConfig().mailTemplateEngine(messages);
        return new MailComposer(engine, messages, APP_URL);
    }
}
