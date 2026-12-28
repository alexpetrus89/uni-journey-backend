package com.alex.unijourneybackend.modules.user.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;

import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.Address;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.TaxCode;

/**
 * The principal travels to Redis and back with the HTTP session. Its lists are declared as
 * {@code List}, which the compiler cannot prove serializable (the warning is suppressed there):
 * this test proves it on the real values.
 */
class SecurityUserAdapterSerializationTest {

    @Test
    void theActiveRoleAndItsAuthoritiesSurviveTheSession() throws Exception {
        SecurityUserAdapter before = new SecurityUserAdapter(account(RoleType.PROFESSOR, RoleType.STUDENT))
            .withActiveRole(RoleType.PROFESSOR);

        SecurityUserAdapter after = roundTrip(before);

        assertThat(after.getUsername()).isEqualTo(before.getUsername());
        assertThat(after.getRoles()).containsExactlyInAnyOrder(RoleType.PROFESSOR, RoleType.STUDENT);
        assertThat(after.getActiveRole()).contains(RoleType.PROFESSOR);
        assertThat(after.getAuthorities())
            .extracting(GrantedAuthority::getAuthority)
            .contains(RoleType.PROFESSOR.authority())
            .containsExactlyElementsOf(before.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList());
        assertThat(after.getUser()).as("the aggregate never reaches Redis").isNull();
    }

    @Test
    void anAccountWithNoActiveRoleYetSurvivesTheSession() throws Exception {
        SecurityUserAdapter after = roundTrip(new SecurityUserAdapter(account(RoleType.PROFESSOR, RoleType.STUDENT)));

        assertThat(after.getActiveRole()).isEmpty();
        assertThat(after.getAuthorities()).isEmpty();
        assertThat(after.getRoles()).containsExactlyInAnyOrder(RoleType.PROFESSOR, RoleType.STUDENT);
    }

    private static User account(RoleType first, RoleType other) {
        User user = new User("mario.rossi@example.com", "Mario", "Rossi", LocalDate.of(1980, 5, 15),
            new TaxCode("RSSMRA80E15H501Z"), first, new Address("Via Roma 1", "Milano", "Italy", "20121"));
        user.grantRole(other);
        return user;
    }

    private static SecurityUserAdapter roundTrip(SecurityUserAdapter principal) throws IOException, ClassNotFoundException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(principal);
        }
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            return (SecurityUserAdapter) in.readObject();
        }
    }
}
