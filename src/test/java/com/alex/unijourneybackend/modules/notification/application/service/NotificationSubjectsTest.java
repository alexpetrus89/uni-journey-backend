package com.alex.unijourneybackend.modules.notification.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.modules.user.domain.event.AccountLockedEvent;
import com.alex.unijourneybackend.modules.user.domain.event.AccountUnlockedEvent;
import com.alex.unijourneybackend.modules.user.domain.event.PasswordChangedEvent;

class NotificationSubjectsTest {

    @Test
    void knownTypesGetAReadableSubject() {
        assertThat(NotificationSubjects.of(AccountUnlockedEvent.EVENT_TYPE)).isEqualTo("Account unlocked - UniJourney");
        assertThat(NotificationSubjects.of(AccountLockedEvent.EVENT_TYPE)).isEqualTo("Account locked - UniJourney");
        assertThat(NotificationSubjects.of(PasswordChangedEvent.EVENT_TYPE)).isEqualTo("Password changed - UniJourney");
    }

    @Test
    void anUnknownTypeNeverLeaksIntoTheSubject() {
        assertThat(NotificationSubjects.of("SOMETHING_NEW")).isEqualTo(NotificationSubjects.FALLBACK);
        assertThat(NotificationSubjects.of(null)).isEqualTo(NotificationSubjects.FALLBACK);
    }
}
