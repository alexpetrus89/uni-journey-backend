package com.alex.unijourneybackend.modules.account.application.query.getlocked;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.account.application.readmodel.LockedAccountView;
import com.alex.unijourneybackend.modules.account.application.support.AccountAdministration;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.application.api.AccountSecurity;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

@Service
public class GetLockedAccountsHandler implements QueryHandler<GetLockedAccountsQuery, List<LockedAccountView>> {

    private final AccountDirectory accounts;
    private final AccountAdministration administration;

    public GetLockedAccountsHandler(AccountDirectory accounts, AccountAdministration administration) {
        this.accounts = accounts;
        this.administration = administration;
    }

    @Override
    @Transactional(readOnly = true)
    public List<LockedAccountView> handle(GetLockedAccountsQuery query) {
        UserId actor = administration.actor(query.actorUsername());
        List<UserId> ids = accounts.findLocked();
        Map<UserId, AccountSummary> summaries = accounts.findAllById(ids);
        return ids
            .stream()
            .filter(summaries::containsKey)
            .map(id -> view(summaries.get(id), accounts.securityOf(id).orElse(null), actor))
            .filter(v -> v != null)
            .toList();
    }

    private static LockedAccountView view(AccountSummary account, AccountSecurity security, UserId actor) {
        if (security == null) return null;
        return new LockedAccountView(
            account.id().toString(),
            account.username(),
            account.firstName(),
            account.lastName(),
            account.roleAuthorities(),
            security.failedLoginAttempts(),
            security.lastFailedLogin(),
            !account.id().equals(actor)
        );
    }


}
