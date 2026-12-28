package com.alex.unijourneybackend.modules.account.application.query.getlocked;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.account.application.readmodel.LockedAccountView;
import com.alex.unijourneybackend.modules.account.application.support.AccountAdministration;
import com.alex.unijourneybackend.modules.admin.application.api.AdminAccess;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.application.api.AccountSecurity;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

@Service
public class GetLockedAccountsHandler implements QueryHandler<GetLockedAccountsQuery, List<LockedAccountView>> {

    private final AccountDirectory accounts;
    private final AccountAdministration administration;
    private final AdminAccess adminAccess;

    public GetLockedAccountsHandler(AccountDirectory accounts, AccountAdministration administration, AdminAccess adminAccess) {
        this.accounts = accounts;
        this.administration = administration;
        this.adminAccess = adminAccess;
    }

    @Override
    @Transactional(readOnly = true)
    public List<LockedAccountView> handle(GetLockedAccountsQuery query) {
        UserId actor = administration.actor(query.actorUsername());
        // nobody but the super admin may act on the super admin's account
        String reserved = adminAccess.forUsername(query.actorUsername())
            .filter(access -> !access.superAdmin())
            .map(access -> access.superAdminAccountId())
            .orElse(null);
        List<UserId> ids = accounts.findLocked();
        Map<UserId, AccountSummary> summaries = accounts.findAllById(ids);
        return ids
            .stream()
            .filter(summaries::containsKey)
            .map(id -> view(summaries.get(id), accounts.securityOf(id).orElse(null), actor, reserved))
            .filter(v -> v != null)
            .toList();
    }

    private static LockedAccountView view(AccountSummary account, AccountSecurity security, UserId actor, String reserved) {
        if (security == null) return null;
        return new LockedAccountView(
            account.id().toString(),
            account.username(),
            account.firstName(),
            account.lastName(),
            account.roleAuthorities(),
            security.failedLoginAttempts(),
            security.lastFailedLogin(),
            security.lockedUntil(),
            !account.id().equals(actor) && !account.id().toString().equals(reserved)
        );
    }


}
