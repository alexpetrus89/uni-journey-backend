package com.alex.unijourneybackend.modules.user.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.modules.user.domain.event.UserRegisteredEvent;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.Address;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.TaxCode;

/** An account created by an administrator announces that its holder must choose the password. */
class UserPasswordSetupTest {

    private static User account() {
        return new User("mario.rossi@example.com", "Mario", "Rossi", LocalDate.of(1980, 5, 15),
            new TaxCode("RSSMRA80E15H501Z"), RoleType.PROFESSOR, new Address("Via Roma 1", "Milano", "Italy", "20121"));
    }

    @Test
    void aNewAccountHasItsPasswordAlready() {
        assertThat(registeredEvent(account()).requiresPasswordSetup()).isFalse();
    }

    @Test
    void requiringThePasswordSetupFlagsTheRegistration() {
        User user = account();
        UserRegisteredEvent before = registeredEvent(user);

        user.requirePasswordSetup();

        UserRegisteredEvent after = registeredEvent(user);
        assertThat(after.requiresPasswordSetup()).isTrue();
        assertThat(after.eventId()).isEqualTo(before.eventId());
        assertThat(user.getDomainEvents()).hasSize(1);
    }

    private static UserRegisteredEvent registeredEvent(User user) {
        return user.getDomainEvents().stream()
            .filter(UserRegisteredEvent.class::isInstance).map(UserRegisteredEvent.class::cast)
            .findFirst().orElseThrow();
    }
}
