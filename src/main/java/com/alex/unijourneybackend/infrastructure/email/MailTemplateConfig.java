package com.alex.unijourneybackend.infrastructure.email;

import java.nio.charset.StandardCharsets;
import java.util.Set;

import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.RuntimeHintsRegistrar;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.ImportRuntimeHints;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

/**
 * The e-mail template engine, separate from the web layer (the backend serves no HTML pages):
 * {@code templates/mail/html/*.html} in HTML mode, {@code templates/mail/text/*.txt} in text mode,
 * wording from {@code mail/messages.properties} through {@code #{...}}.
 */
@Configuration
@ImportRuntimeHints(MailTemplateConfig.MailResourcesHints.class)
public class MailTemplateConfig {

    static final String TEMPLATES = "templates/mail/";
    static final String MESSAGES = "mail/messages";

    /** Messages of the e-mails and of the notifications (in-app text and e-mail subject). */
    @Bean
    MessageSource mailMessageSource() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename(MESSAGES);
        source.setDefaultEncoding(StandardCharsets.UTF_8.name());
        source.setFallbackToSystemLocale(false);
        // always MessageFormat: a quote is written '' in every message, with or without arguments
        source.setAlwaysUseMessageFormat(true);
        return source;
    }

    @Bean
    SpringTemplateEngine mailTemplateEngine(@Qualifier("mailMessageSource") MessageSource messages) {
        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.addTemplateResolver(resolver("html/*", ".html", TemplateMode.HTML, 1));
        engine.addTemplateResolver(resolver("text/*", ".txt", TemplateMode.TEXT, 2));
        engine.setTemplateEngineMessageSource(messages);
        return engine;
    }

    private static ClassLoaderTemplateResolver resolver(String pattern, String suffix, TemplateMode mode, int order) {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix(TEMPLATES);
        resolver.setSuffix(suffix);
        resolver.setTemplateMode(mode);
        resolver.setResolvablePatterns(Set.of(pattern));
        resolver.setCharacterEncoding(StandardCharsets.UTF_8.name());
        resolver.setCheckExistence(true);
        resolver.setCacheable(true);
        resolver.setOrder(order);
        return resolver;
    }

    /** Native image: templates and messages are read from the classpath at runtime. */
    static class MailResourcesHints implements RuntimeHintsRegistrar {
        @Override
        public void registerHints(RuntimeHints hints, ClassLoader classLoader) {
            hints.resources().registerPattern(TEMPLATES + "**");
            hints.resources().registerPattern(MESSAGES + "*.properties");
        }
    }
}
