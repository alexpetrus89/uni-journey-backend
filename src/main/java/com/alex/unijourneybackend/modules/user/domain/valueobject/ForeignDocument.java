package com.alex.unijourneybackend.modules.user.domain.valueobject;

import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;

import com.alex.unijourneybackend.common.domain.guard.Guard;

/**
 * An identity document of another country, for who has no Italian tax code. The number alone is not enough: two countries
 * can give the same one. Spaces and hyphens are only a way to print it, so they are left out.
 */
public record ForeignDocument(Kind kind, String country, String number) implements PersonalId {

    public enum Kind { PASSPORT, NATIONAL_ID }

    private static final Set<String> COUNTRIES = Set.of(Locale.getISOCountries());

    public ForeignDocument {
        Guard.notNull(kind, "the kind of document must not be null");
        Guard.isTrue(country != null && COUNTRIES.contains(country), "the country of the document must be an ISO 3166 code");
        Guard.isTrue(!Address.ITALY.equals(country), "an Italian citizen is identified by the tax code");
        Guard.hasText(number, "the number of the document must not be blank");
        number = number.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
        Guard.isTrue(number.matches("[A-Z0-9]{4,20}"), "the number of the document must be made of 4 to 20 letters and digits");
    }

    static ForeignDocument of(String kind, String country, String number) {
        Kind known = Stream.of(Kind.values()).filter(candidate -> candidate.name().equals(kind)).findFirst().orElse(null);
        return new ForeignDocument(Guard.notNull(known, "the kind of document is not known"), country, number);
    }

    @Override public String value() { return kind + " " + country + " " + number; }

    @Override public String toString() { return value(); }
}
