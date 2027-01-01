package com.alex.unijourneybackend.modules.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.common.domain.exception.DomainValidationException;
import com.alex.unijourneybackend.common.domain.exception.SelfActionForbiddenException;
import com.alex.unijourneybackend.modules.account.application.command.addprofile.AddAccountProfileCommand;
import com.alex.unijourneybackend.modules.account.application.command.addprofile.AddAccountProfileHandler;
import com.alex.unijourneybackend.modules.account.application.command.removeprofile.RemoveAccountProfileCommand;
import com.alex.unijourneybackend.modules.account.application.command.removeprofile.RemoveAccountProfileHandler;
import com.alex.unijourneybackend.modules.account.application.query.getlocked.GetLockedAccountsHandler;
import com.alex.unijourneybackend.modules.account.application.query.getlocked.GetLockedAccountsQuery;
import com.alex.unijourneybackend.modules.account.application.readmodel.AccountView;
import com.alex.unijourneybackend.modules.account.application.support.AccountAdministration;
import com.alex.unijourneybackend.modules.account.application.support.AccountViewAssembler;
import com.alex.unijourneybackend.modules.admin.application.api.AdminAccess;
import com.alex.unijourneybackend.modules.admin.application.api.AdminAccessView;
import com.alex.unijourneybackend.modules.admin.application.api.AdminProfiles;
import com.alex.unijourneybackend.modules.professor.application.api.ProfessorProfileSummary;
import com.alex.unijourneybackend.modules.professor.application.api.ProfessorProfiles;
import com.alex.unijourneybackend.modules.student.application.api.StudentProfileSummary;
import com.alex.unijourneybackend.modules.student.application.api.StudentProfiles;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.application.api.AccountSecurity;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** Admin endpoints on accounts: profile actions, SELF_ACTION_FORBIDDEN, student body. */
class AccountProfilesTest {

    private static final String ADMIN = "admin@example.com";
    private static final UserId ADMIN_ID = UserId.newId();
    private static final UserId TARGET = UserId.newId();

    private final AccountDirectory accounts = mock(AccountDirectory.class);
    private final StudentProfiles students = mock(StudentProfiles.class);
    private final ProfessorProfiles professors = mock(ProfessorProfiles.class);
    private final AdminProfiles admins = mock(AdminProfiles.class);

    private final AdminAccess adminAccess = mock(AdminAccess.class);

    private final AccountAdministration administration = new AccountAdministration(accounts);
    private static final Instant NOW = Instant.parse("2026-12-03T10:00:00Z");
    private final AccountViewAssembler assembler =
        new AccountViewAssembler(accounts, students, professors, adminAccess, Clock.fixed(NOW, ZoneOffset.UTC));

    private static AccountSummary summary(UserId id, String username, RoleType... roles) {
        return new AccountSummary(id, username, "Mario", "Rossi", LocalDate.of(1980, 5, 15), 46,
            "RSSMRA80E15H501Z", null, "Via Roma 1", "Milano", "Italy", "20121", Set.of(roles));
    }

    private void actingAsSuperAdmin(boolean superAdmin) {
        String superAdminId = (superAdmin ? ADMIN_ID : TARGET).toString();
        when(adminAccess.forUsername(ADMIN)).thenReturn(
            Optional.of(new AdminAccessView(ADMIN_ID.toString(), superAdmin, Set.of(), superAdminId)));
    }

    @BeforeEach
    void setUp() {
        actingAsSuperAdmin(true);
        when(accounts.securityOf(any())).thenAnswer(inv ->
            Optional.of(new AccountSecurity(inv.getArgument(0), false, null, true, 0, null, null)));
        AccountSummary admin = summary(ADMIN_ID, ADMIN, RoleType.ADMIN, RoleType.STUDENT);
        when(accounts.requireByUsername(ADMIN)).thenReturn(admin);
        when(accounts.requireById(ADMIN_ID)).thenReturn(admin);
        when(students.findProfile(any())).thenReturn(Optional.empty());
        when(professors.findProfile(any())).thenReturn(Optional.empty());
    }

    @Test
    void theViewListsRolesProfilesAndTheAllowedActions() {
        when(accounts.requireById(TARGET)).thenReturn(summary(TARGET, "x@example.com", RoleType.STUDENT, RoleType.PROFESSOR));
        when(students.findProfile(TARGET)).thenReturn(Optional.of(new StudentProfileSummary("100001", "INGEGNERIA")));
        when(professors.findProfile(TARGET)).thenReturn(Optional.of(new ProfessorProfileSummary("PROF0001")));

        AccountView view = assembler.assemble(TARGET, ADMIN_ID);

        assertThat(view.roles()).containsExactly("ROLE_PROFESSOR", "ROLE_STUDENT");
        assertThat(view.student()).isEqualTo(new AccountView.StudentProfile("100001", "INGEGNERIA"));
        assertThat(view.professor()).isEqualTo(new AccountView.ProfessorProfile("PROF0001"));
        assertThat(view.addable()).containsExactly(RoleType.ADMIN);
        assertThat(view.removable()).containsExactlyInAnyOrder(RoleType.STUDENT, RoleType.PROFESSOR);
    }

    @Test
    void onlyTheSuperAdminIsOfferedTheAdminProfile() {
        actingAsSuperAdmin(false);
        when(accounts.requireById(TARGET)).thenReturn(summary(TARGET, "x@example.com", RoleType.STUDENT));
        assertThat(assembler.assemble(TARGET, ADMIN_ID).addable()).containsExactly(RoleType.PROFESSOR);

        when(accounts.requireById(TARGET)).thenReturn(summary(TARGET, "x@example.com", RoleType.STUDENT, RoleType.ADMIN));
        assertThat(assembler.assemble(TARGET, ADMIN_ID).removable()).containsExactly(RoleType.STUDENT);
    }

    @Test
    void theSuperAdminsLockedAccountIsNotOfferedForUnlockToTheOthers() {
        when(accounts.findLocked()).thenReturn(List.of(TARGET));
        when(accounts.findAllById(List.of(TARGET))).thenReturn(Map.of(TARGET, summary(TARGET, "x@example.com", RoleType.ADMIN)));
        GetLockedAccountsHandler handler = new GetLockedAccountsHandler(accounts, administration, adminAccess);

        assertThat(handler.handle(new GetLockedAccountsQuery(ADMIN))).extracting(view -> view.canUnlock()).containsExactly(true);

        actingAsSuperAdmin(false); // here TARGET is the super admin
        assertThat(handler.handle(new GetLockedAccountsQuery(ADMIN))).extracting(view -> view.canUnlock()).containsExactly(false);
    }

    @Test
    void theLastProfileIsNeverOfferedForRemoval() {
        when(accounts.requireById(TARGET)).thenReturn(summary(TARGET, "x@example.com", RoleType.STUDENT));

        AccountView view = assembler.assemble(TARGET, ADMIN_ID);

        assertThat(view.removable()).isEmpty();
        assertThat(view.addable()).containsExactlyInAnyOrder(RoleType.ADMIN, RoleType.PROFESSOR);
        assertThat(view.professor()).isNull();
    }

    @Test
    void anAdminSeesTheirOwnAccountWithoutWriteActions() {
        AccountView view = assembler.assemble(ADMIN_ID, ADMIN_ID);

        assertThat(view.addable()).isEmpty();
        assertThat(view.removable()).isEmpty();
    }

    @Test
    void anAdminCannotChangeTheirOwnAccount() {
        AddAccountProfileHandler add = new AddAccountProfileHandler(administration, students, professors, admins, assembler);
        RemoveAccountProfileHandler remove = new RemoveAccountProfileHandler(administration, students, professors, admins, assembler);

        assertThatThrownBy(() -> add.handle(new AddAccountProfileCommand(ADMIN, ADMIN_ID, RoleType.PROFESSOR, null, null, null, null)))
            .isInstanceOf(SelfActionForbiddenException.class);
        assertThatThrownBy(() -> remove.handle(new RemoveAccountProfileCommand(ADMIN, ADMIN_ID, RoleType.STUDENT)))
            .isInstanceOf(SelfActionForbiddenException.class);
        verifyNoInteractions(admins);

        verify(students, never()).removeProfile(any());
        verify(professors, never()).addProfile(any());
    }

    @Test
    void addingProfilesDelegatesToTheirModules() {
        when(accounts.requireById(TARGET)).thenReturn(summary(TARGET, "x@example.com", RoleType.STUDENT));
        AddAccountProfileHandler add = new AddAccountProfileHandler(administration, students, professors, admins, assembler);

        add.handle(new AddAccountProfileCommand(ADMIN, TARGET, RoleType.PROFESSOR, null, null, null, null));
        add.handle(new AddAccountProfileCommand(ADMIN, TARGET, RoleType.ADMIN, null, null, null, null));
        add.handle(new AddAccountProfileCommand(ADMIN, TARGET, RoleType.STUDENT, "INGEGNERIA", "Automazione", null, null));

        verify(professors).addProfile(TARGET);
        verify(admins).addProfile(TARGET);
        verify(students).addProfile(TARGET, "INGEGNERIA", "Automazione", "ORD270", null);
    }

    @Test
    void aStudentProfileNeedsADegreeCourse() {
        AddAccountProfileHandler add = new AddAccountProfileHandler(administration, students, professors, admins, assembler);

        assertThatThrownBy(() -> add.handle(new AddAccountProfileCommand(ADMIN, TARGET, RoleType.STUDENT, " ", null, null, null)))
            .isInstanceOf(DomainValidationException.class);
        verify(students, never()).addProfile(any(), any(), any(), any(), any());
    }
}
