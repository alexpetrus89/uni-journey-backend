package com.alex.unijourneybackend.modules.notification.application.service;

import java.util.Map;

/**
 * Human-readable e-mail subject for a notification type (the domain event type). The type itself
 * stays the machine key of the notification (WebSocket topic, frontend icons); only the e-mail
 * shows this text.
 */
public final class NotificationSubjects {

    static final String FALLBACK = "New notification - UniJourney";

    private static final Map<String, String> SUBJECTS = Map.ofEntries(
        Map.entry("USER_REGISTERED", "Welcome to UniJourney"),
        Map.entry("USER_DELETED", "Account deleted - UniJourney"),
        Map.entry("ACCOUNT_LOCKED", "Account locked - UniJourney"),
        Map.entry("ACCOUNT_UNLOCKED", "Account unlocked - UniJourney"),
        Map.entry("PASSWORD_CHANGED", "Password changed - UniJourney"),
        Map.entry("PASSWORD_RESET", "Password reset completed - UniJourney"),
        Map.entry("EXAM_APPEAL_SCHEDULED", "New exam session - UniJourney"),
        Map.entry("EXAM_APPEAL_BOOKED", "Exam booking confirmed - UniJourney"),
        Map.entry("EXAM_APPEAL_BOOKING_CANCELLED", "Exam booking cancelled - UniJourney"),
        Map.entry("EXAM_OUTCOME", "New exam result - UniJourney"),
        Map.entry("EXAM_OUTCOME_RESOLVED", "Exam result closed - UniJourney"),
        Map.entry("EXAMINATION_ACCEPTED", "Exam recorded in your booklet - UniJourney"),
        Map.entry("STUDY_PLAN_UPDATED", "Study plan updated - UniJourney"),
        Map.entry("FACULTY_NEWS", "News from your faculty - UniJourney"));

    private NotificationSubjects() {}

    public static String of(String type) {
        return type == null ? FALLBACK : SUBJECTS.getOrDefault(type, FALLBACK);
    }
}
