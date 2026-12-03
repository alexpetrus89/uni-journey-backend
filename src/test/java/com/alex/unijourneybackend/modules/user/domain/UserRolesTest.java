package com.alex.unijourneybackend.modules.user.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.NoSuchElementException;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.common.domain.exception.InvalidDomainStateException;
import com.alex.unijourneybackend.common.domain.exception.LastProfileException;
import com.alex.unijourneybackend.common.domain.exception.ProfileExistsException;
import com.alex.unijourneybackend.modules.user.domain.event.AccountUnlockedEvent;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.model.UserSnapshot;
import com.alex.unijourneybackend.modules.user.domain.valueobject.Address;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.TaxCode;

class UserRolesTest {

    private static User account(RoleType role) {
        return new User("mario.rossi@example.com", "Mario", "Rossi", LocalDate.of(1980, 5, 15),
            new TaxCode("RSSMRA80E15H501Z"), role, new Address("Via Roma 1", "Milano", "Italy", "20121"));
    }

    @Test
    void unlockingLiftsTheLockAndClearsTheFailedAttempts() {
        User user = account(RoleType.STUDENT);
        for (int i = 0; i < User.MAX_FAILED_LOGIN_ATTEMPTS; i++) user.registerFailedLogin();
        assertThat(user.isLocked()).isTrue();

        user.clearEvents();
        user.unlock(AccountUnlockedEvent.Reason.ADMINISTRATOR);

        assertThat(user.isLocked()).isFalse();
        assertThat(user.getFailedLoginAttempts()).isZero();
        assertThat(user.getDomainEvents()).singleElement()
            .isInstanceOfSatisfying(AccountUnlockedEvent.class, e -> {
                assertThat(e.username()).isEqualTo(user.getUsername());
                assertThat(e.reason()).isEqualTo(AccountUnlockedEvent.Reason.ADMINISTRATOR);
            });
    }

    @Test
    void unlockingAnAccountThatIsNotLockedRecordsNothing() {
        User user = account(RoleType.STUDENT);
        user.clearEvents();

        user.unlock(AccountUnlockedEvent.Reason.PASSWORD_RESET);

        assertThat(user.getDomainEvents()).isEmpty();
    }

    @Test
    void aNewAccountHasExactlyItsFirstRole() {
        User user = account(RoleType.STUDENT);

        assertThat(user.getRoles()).containsExactly(RoleType.STUDENT);
        assertThat(user.primaryRole()).isEqualTo(RoleType.STUDENT);
    }

    @Test
    void grantingRolesAddsProfilesAndThePrimaryRoleFollowsThePriority() {
        User user = account(RoleType.STUDENT);

        user.grantRole(RoleType.PROFESSOR);
        assertThat(user.getRoles()).containsExactlyInAnyOrder(RoleType.STUDENT, RoleType.PROFESSOR);
        assertThat(user.primaryRole()).isEqualTo(RoleType.PROFESSOR);

        user.grantRole(RoleType.ADMIN);
        assertThat(user.primaryRole()).isEqualTo(RoleType.ADMIN);
        assertThat(RoleType.authoritiesOf(user.getRoles()))
            .containsExactly("ROLE_ADMIN", "ROLE_PROFESSOR", "ROLE_STUDENT");
    }

    @Test
    void aRoleCannotBeGrantedTwice() {
        User user = account(RoleType.PROFESSOR);

        assertThatThrownBy(() -> user.grantRole(RoleType.PROFESSOR)).isInstanceOf(ProfileExistsException.class);
    }

    @Test
    void revokingRemovesTheRoleButNeverTheLastOne() {
        User user = account(RoleType.STUDENT);
        user.grantRole(RoleType.PROFESSOR);

        user.revokeRole(RoleType.STUDENT);
        assertThat(user.getRoles()).containsExactly(RoleType.PROFESSOR);

        assertThatThrownBy(() -> user.revokeRole(RoleType.PROFESSOR)).isInstanceOf(LastProfileException.class);
        assertThat(user.getRoles()).containsExactly(RoleType.PROFESSOR);
    }

    @Test
    void revokingARoleTheAccountDoesNotHaveIsNotFound() {
        User user = account(RoleType.STUDENT);
        user.grantRole(RoleType.ADMIN);

        assertThatThrownBy(() -> user.revokeRole(RoleType.PROFESSOR)).isInstanceOf(NoSuchElementException.class);
    }

    @Test
    void theRolesSurviveASnapshotRoundTrip() {
        User user = account(RoleType.ADMIN);
        user.grantRole(RoleType.STUDENT);

        User restored = new User(user.snapshot());

        assertThat(restored.getRoles()).containsExactlyInAnyOrder(RoleType.ADMIN, RoleType.STUDENT);
        assertThat(restored.getId()).isEqualTo(user.getId());
    }

    @Test
    void anActiveAccountWithoutRolesIsCorrupted() {
        UserSnapshot s = account(RoleType.STUDENT).snapshot();
        UserSnapshot withoutRoles = new UserSnapshot(s.id(), s.username(), s.firstName(), s.lastName(), s.dob(),
            s.taxCode(), s.phoneNumber(), Set.of(), s.address(), s.credentials(), false);

        assertThatThrownBy(() -> new User(withoutRoles)).isInstanceOf(InvalidDomainStateException.class);
    }

    @Test
    void rolesAreParsedFromTheirAuthority() {
        assertThat(RoleType.parse("ROLE_STUDENT")).contains(RoleType.STUDENT);
        assertThat(RoleType.parse("professor")).contains(RoleType.PROFESSOR);
        assertThat(RoleType.parse("ROLE_GUEST")).isEmpty();
        assertThat(RoleType.parse(null)).isEmpty();
    }
}
