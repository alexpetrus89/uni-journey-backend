package com.alex.unijourneybackend.modules.notification.application.dto;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * What a notification says, as data: a message key and its arguments, never a composed sentence.
 * The wording is {@code notification.<key>.text} in {@code mail/messages.properties} and is
 * composed by {@code NotificationContentRenderer}.
 *
 * @param key      e.g. {@code exam-outcome.graded}
 * @param args     the {@code {0}, {1}...} arguments, already as text or numbers
 * @param details  free text written by a user (a faculty news, a student's note), shown as is
 *                 below the text; null when there is none
 */
public record NotificationContent(String key, List<Object> args, String details) {

    public NotificationContent {
        if (key == null || key.isBlank()) throw new IllegalArgumentException("key must not be blank");
        args = List.copyOf(Objects.requireNonNull(args, "args must not be null"));
        details = details == null || details.isBlank() ? null : details;
    }

    public static NotificationContent of(String key, Object... args) {
        return new NotificationContent(key, Arrays.asList(args), null);
    }

    public NotificationContent withDetails(String text) {
        return new NotificationContent(key, args, text);
    }
}
