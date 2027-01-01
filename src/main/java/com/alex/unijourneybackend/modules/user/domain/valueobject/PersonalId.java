package com.alex.unijourneybackend.modules.user.domain.valueobject;

import java.util.Locale;
import java.util.Optional;

import com.alex.unijourneybackend.common.domain.exception.DomainValidationException;
import com.alex.unijourneybackend.common.domain.guard.Guard;

/**
 * What tells a person apart from the others: the Italian tax code or, for who has none, a document of another country.
 * <p>
 * {@link #value()} is the canonical text, the only form that leaves the domain: two identifiers are the same person if and
 * only if their texts are equal. {@link #parse} reads it back.
 */
public sealed interface PersonalId permits TaxCode, ForeignDocument {

    String value();

    static PersonalId parse(String text) {
        Guard.hasText(text, "the personal identifier must not be blank");
        String canonical = text.strip().toUpperCase(Locale.ROOT);
        String[] parts = canonical.split(" ", 3);
        return parts.length == 3 ? ForeignDocument.of(parts[0], parts[1], parts[2]) : new TaxCode(canonical);
    }

    /** Empty when the text identifies nobody: no account can have it. */
    static Optional<PersonalId> tryParse(String text) {
        try {
            return Optional.of(parse(text));
        } catch (DomainValidationException _) {
            return Optional.empty();
        }
    }
}
