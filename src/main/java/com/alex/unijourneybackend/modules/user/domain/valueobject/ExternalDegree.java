package com.alex.unijourneybackend.modules.user.domain.valueobject;

import java.time.LocalDate;
import java.util.Locale;
import java.util.Set;

import com.alex.unijourneybackend.common.domain.guard.Guard;

/**
 * A degree a person says they hold from another university, Italian or not.
 *
 * @param country ISO 3166 code of the country of the university
 * @param grade   as the other university writes it, null when it gives none: scales differ and have no exact conversion, so it is
 *                shown and never computed with
 */
public record ExternalDegree(String university, String title, String country, LocalDate awardedOn, String grade) {

    public static final int TEXT_MAX_LENGTH = 150;
    public static final int GRADE_MAX_LENGTH = 20;
    private static final Set<String> COUNTRIES = Set.of(Locale.getISOCountries());

    public ExternalDegree {
        university = text(university, "the university", TEXT_MAX_LENGTH);
        title = text(title, "the title of the degree", TEXT_MAX_LENGTH);
        Guard.isTrue(country != null && COUNTRIES.contains(country), "the country of the university must be an ISO 3166 code");
        Guard.notNull(awardedOn, "the day of the degree must not be null");
        grade = grade == null || grade.isBlank() ? null : text(grade, "the grade", GRADE_MAX_LENGTH);
    }

    private static String text(String value, String what, int max) {
        Guard.hasText(value, what + " must not be blank");
        String clean = value.strip();
        Guard.isTrue(clean.length() <= max, what + " must be at most " + max + " characters");
        return clean;
    }
}
