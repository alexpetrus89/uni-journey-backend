package com.alex.unijourneybackend.modules.institution.application.api;

import java.util.Locale;

import com.alex.unijourneybackend.modules.institution.domain.model.Institution;

/**
 * The university, as every page, e-mail and document shows it. Plain values: it is kept in Redis, where the version
 * before or after this one may read it. What is optional may be null.
 *
 * @param language    "it" or "en": of the e-mails and of the notifications
 * @param logoVersion changes with the logo; null without one
 */
public record InstitutionProfile(
    String name,
    String englishName,
    String shortName,
    String color,
    String address,
    String phone,
    String email,
    String website,
    String language,
    String logoVersion
) {

    public static InstitutionProfile of(Institution institution, String logoVersion) {
        return new InstitutionProfile(institution.name(), institution.englishName(), institution.shortName(), institution.color().value(),
            institution.address(), institution.phone(), institution.email(), institution.website(),
            institution.language().locale().getLanguage(), logoVersion);
    }

    public Locale locale() { return Locale.forLanguageTag(language); }

    public String nameIn(Locale locale) {
        return englishName != null && Locale.ENGLISH.getLanguage().equals(locale.getLanguage()) ? englishName : name;
    }
}
