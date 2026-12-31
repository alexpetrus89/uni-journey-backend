package com.alex.unijourneybackend.modules.institution.domain.model;

import java.time.LocalDate;
import java.util.UUID;

import com.alex.unijourneybackend.common.domain.guard.Guard;

/** What the university tells whoever opens its pages, signed in or not, from the first day to the last, both included. */
public record Notice(UUID id, NoticeLevel level, String italian, String english, LocalDate startsOn, LocalDate endsOn) {

    public static final int TEXT_MAX_LENGTH = 300;

    public Notice {
        Guard.notNull(id, "id must not be null");
        Guard.notNull(level, "The level is mandatory.");
        italian = text(italian, "Italian");
        english = text(english, "English");
        Guard.notNull(startsOn, "The first day is mandatory.");
        Guard.notNull(endsOn, "The last day is mandatory.");
        Guard.isTrue(!endsOn.isBefore(startsOn), "The last day cannot come before the first one.");
    }

    private static String text(String value, String language) {
        Guard.hasText(value, "The %s text is mandatory.".formatted(language));
        String trimmed = value.trim();
        Guard.isTrue(trimmed.length() <= TEXT_MAX_LENGTH, "The %s text must be at most %d characters.".formatted(language, TEXT_MAX_LENGTH));
        return trimmed;
    }
}
