package com.alex.unijourneybackend.modules.account.application.support;

import java.util.Objects;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.domain.exception.SelfActionForbiddenException;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** Who is acting: an administrator never changes their own account through the admin endpoints. */
@Component
public class AccountAdministration {

    private final AccountDirectory accounts;

    public AccountAdministration(AccountDirectory accounts) {
        this.accounts = accounts;
    }

    /** The account id of the administrator with this username. */
    public UserId actor(String actorUsername) {
        return accounts.requireByUsername(Objects.requireNonNull(actorUsername, "actor must not be null")).id();
    }

    /**
     * @return the actor's account id
     * @throws SelfActionForbiddenException (403) if {@code target} is the actor's own account
     */
    public UserId requireOtherAccount(String actorUsername, UserId target) {
        UserId actor = actor(actorUsername);
        if (actor.equals(Objects.requireNonNull(target, "target must not be null")))
            throw new SelfActionForbiddenException();
        return actor;
    }
}
