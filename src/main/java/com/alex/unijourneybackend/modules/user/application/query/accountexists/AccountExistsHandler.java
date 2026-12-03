package com.alex.unijourneybackend.modules.user.application.query.accountexists;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;

@Service
public class AccountExistsHandler implements QueryHandler<AccountExistsQuery, Boolean> {

    private final AccountDirectory accounts;

    public AccountExistsHandler(AccountDirectory accounts) {
        this.accounts = accounts;
    }

    @Override
    public Boolean handle(AccountExistsQuery query) {
        return accounts.existsByUsernameOrTaxCode(query.username(), query.taxCode());
    }
}
