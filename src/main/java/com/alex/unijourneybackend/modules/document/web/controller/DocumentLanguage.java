package com.alex.unijourneybackend.modules.document.web.controller;

import java.util.Locale;

/**
 * The languages the documents are written in: Italian and English (the default). An explicit
 * {@code lang} parameter wins over the request's Accept-Language.
 */
final class DocumentLanguage {

    static final Locale ITALIAN = Locale.ITALIAN;
    static final Locale ENGLISH = Locale.ENGLISH;

    private DocumentLanguage() {}

    static Locale resolve(String lang, Locale requestLocale) {
        String language = lang != null && !lang.isBlank() ? lang.strip()
            : requestLocale == null ? "" : requestLocale.getLanguage();
        return language.toLowerCase(Locale.ROOT).startsWith("it") ? ITALIAN : ENGLISH;
    }
}
