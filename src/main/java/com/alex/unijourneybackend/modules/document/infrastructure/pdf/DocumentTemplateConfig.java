package com.alex.unijourneybackend.modules.document.infrastructure.pdf;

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
 * The template engine of the PDF documents, separate from the e-mail one: one
 * {@code templates/documents/<slug>.html} per document type, wording in
 * {@code documents/messages[_it].properties} (English is the default).
 */
@Configuration
@ImportRuntimeHints(DocumentTemplateConfig.DocumentResourcesHints.class)
public class DocumentTemplateConfig {

    static final String TEMPLATES = "templates/documents/";
    static final String MESSAGES = "documents/messages";

    @Bean
    MessageSource documentMessageSource() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename(MESSAGES);
        source.setDefaultEncoding(StandardCharsets.UTF_8.name());
        source.setFallbackToSystemLocale(false);
        source.setAlwaysUseMessageFormat(true);
        return source;
    }

    @Bean
    SpringTemplateEngine documentTemplateEngine(@Qualifier("documentMessageSource") MessageSource messages) {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix(TEMPLATES);
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setResolvablePatterns(Set.of("*"));
        resolver.setCharacterEncoding(StandardCharsets.UTF_8.name());
        resolver.setCheckExistence(true);
        resolver.setCacheable(true);

        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        engine.setTemplateEngineMessageSource(messages);
        return engine;
    }

    /** Native image: templates and messages are read from the classpath at runtime. */
    static class DocumentResourcesHints implements RuntimeHintsRegistrar {
        @Override
        public void registerHints(RuntimeHints hints, ClassLoader classLoader) {
            hints.resources().registerPattern(TEMPLATES + "**");
            hints.resources().registerPattern(MESSAGES + "*.properties");
        }
    }
}
