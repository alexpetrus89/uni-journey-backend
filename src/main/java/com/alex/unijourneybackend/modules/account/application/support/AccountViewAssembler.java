package com.alex.unijourneybackend.modules.account.application.support;

import java.time.Clock;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.NoSuchElementException;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.account.application.readmodel.AccountView;
import com.alex.unijourneybackend.modules.account.application.readmodel.MyAccountView;
import com.alex.unijourneybackend.modules.admin.application.api.AdminAccess;
import com.alex.unijourneybackend.modules.professor.application.api.ProfessorProfiles;
import com.alex.unijourneybackend.modules.student.application.api.StudentProfiles;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.application.api.AccountSecurity;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** Builds {@link AccountView}: account data, profiles, and the profile actions allowed to the caller. */
@Component
public class AccountViewAssembler {

    private final AccountDirectory accounts;
    private final StudentProfiles students;
    private final ProfessorProfiles professors;
    private final AdminAccess adminAccess;
    private final Clock clock;

    public AccountViewAssembler(AccountDirectory accounts, StudentProfiles students, ProfessorProfiles professors, AdminAccess adminAccess, Clock clock) {
        this.accounts = accounts;
        this.students = students;
        this.professors = professors;
        this.adminAccess = adminAccess;
        this.clock = clock;
    }

    /**
     * @param actorId the administrator asking: on their own account no write action is offered,
     *                and the ADMIN profile is offered to the super admin only (the URL is refused to the others)
     */
    public AccountView assemble(UserId accountId, UserId actorId) {
        AccountSummary account = accounts.requireById(accountId);
        boolean self = account.id().equals(actorId);
        AccountView.Security security = security(accountId);

        Set<RoleType> addable = EnumSet.noneOf(RoleType.class);
        Set<RoleType> removable = EnumSet.noneOf(RoleType.class);
        if (!self) {
            boolean superAdmin = isSuperAdmin(actorId);
            for (RoleType role : RoleType.values()) {
                if (role == RoleType.ADMIN && !superAdmin) continue;
                if (!account.hasRole(role)) addable.add(role);
                else if (account.roles().size() > 1) removable.add(role);
            }
        }

        return new AccountView(
            account.id().toString(),
            account.username(),
            account.firstName(),
            account.lastName(),
            account.taxCode(),
            account.roleAuthorities(),
            students
                .findProfile(accountId)
                .map(s -> new AccountView.StudentProfile(s.register(), s.degreeCourse()))
                .orElse(null),
            professors
                .findProfile(accountId)
                .map(p -> new AccountView.ProfessorProfile(p.professorCode()))
                .orElse(null),
            addable,
            removable,
            security,
            !self && security.locked(),
            !self);
    }

    private boolean isSuperAdmin(UserId actorId) {
        return adminAccess
            .forUsername(accounts.requireById(actorId).username())
            .filter(view -> view.superAdmin())
            .isPresent();
    }

    /** Sign-in state for the admin view. */
    public AccountView.Security security(UserId accountId) {
        AccountSecurity s = accounts
            .securityOf(accountId)
            .orElseThrow(() -> new NoSuchElementException("Account with id '%s' not found.".formatted(accountId)));
        return new AccountView.Security(
            s.locked(),
            s.lockedUntil(),
            s.failedLoginAttempts(),
            s.lastFailedLogin(),
            s.passwordExpiresOn(),
            s.passwordExpired(LocalDate.now(clock))
        );
    }

    /** The account of {@code username}, for its holder ({@code GET /me/account}). */
    public MyAccountView assembleOwn(String username) {
        AccountSummary account = accounts.requireByUsername(username);
        return new MyAccountView(
            account.username(),
            account.firstName(),
            account.lastName(),
            account.dob(),
            account.taxCode(),
            account.phone(),
            account.street(),
            account.zip(),
            account.city(),
            account.country(),
            account.roleAuthorities(),
            students
                .findProfile(account.id())
                .map(s -> new AccountView.StudentProfile(s.register(), s.degreeCourse()))
                .orElse(null),
            professors
                .findProfile(account.id())
                .map(p -> new AccountView.ProfessorProfile(p.professorCode()))
                .orElse(null));
    }


}
