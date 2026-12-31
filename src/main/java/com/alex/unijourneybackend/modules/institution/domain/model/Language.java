package com.alex.unijourneybackend.modules.institution.domain.model;

import java.util.Locale;

/** The languages the application is written in. The names are stored: never rename one. */
public enum Language {

    IT(Locale.ITALIAN),
    EN(Locale.ENGLISH);

    private final Locale locale;

    Language(Locale locale) {
        this.locale = locale;
    }

    public Locale locale() { return locale; }
}
