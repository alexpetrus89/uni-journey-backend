package com.alex.unijourneybackend.modules.document.web.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;

import org.junit.jupiter.api.Test;

class DocumentLanguageTest {

    @Test
    void theParameterWinsOverTheRequestLanguage() {
        assertThat(DocumentLanguage.resolve("it", Locale.ENGLISH)).isEqualTo(Locale.ITALIAN);
        assertThat(DocumentLanguage.resolve("en", Locale.ITALY)).isEqualTo(Locale.ENGLISH);
    }

    @Test
    void fallsBackToTheRequestLanguageThenToEnglish() {
        assertThat(DocumentLanguage.resolve(null, Locale.ITALY)).isEqualTo(Locale.ITALIAN);
        assertThat(DocumentLanguage.resolve(" ", Locale.GERMAN)).isEqualTo(Locale.ENGLISH);
        assertThat(DocumentLanguage.resolve("fr", null)).isEqualTo(Locale.ENGLISH);
    }
}
