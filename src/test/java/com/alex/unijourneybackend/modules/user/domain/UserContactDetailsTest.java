package com.alex.unijourneybackend.modules.user.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.Address;
import com.alex.unijourneybackend.modules.user.domain.valueobject.PhoneNumber;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.TaxCode;

class UserContactDetailsTest {

    private static User account() {
        return new User("mario.rossi@example.com", "Mario", "Rossi", LocalDate.of(1980, 5, 15),
            new TaxCode("RSSMRA80E15H501Z"), RoleType.STUDENT, new Address("Via Roma 1", "Milano", "IT", "20121"));
    }

    @Test
    void theHolderChangesAddressAndPhoneButNotTheIdentity() {
        User user = account();

        user.updateContactDetails(new Address("Via Po 2", "Torino", "IT", "10121"), new PhoneNumber("+390111234567"));

        assertThat(user.getAddress()).isEqualTo(new Address("Via Po 2", "Torino", "IT", "10121"));
        assertThat(user.getPhoneNumber().value()).isEqualTo("+390111234567");
        assertThat(user.getFirstName()).isEqualTo("Mario");
        assertThat(user.getPersonalId().value()).isEqualTo("RSSMRA80E15H501Z");
        assertThat(user.getDob()).isEqualTo(LocalDate.of(1980, 5, 15));
    }

    @Test
    void invalidContactDetailsAreRejectedByTheValueObjects() {
        assertThatThrownBy(() -> new Address("Via Po 2", "Torino", "IT", "1012")).isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> new PhoneNumber("123")).isInstanceOf(RuntimeException.class);
    }
}
