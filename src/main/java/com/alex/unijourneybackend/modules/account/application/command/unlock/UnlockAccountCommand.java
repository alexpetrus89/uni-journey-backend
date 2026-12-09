package com.alex.unijourneybackend.modules.account.application.command.unlock;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.account.application.readmodel.AccountView;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

import jakarta.validation.constraints.NotNull;

/** {@code POST /api/v1/accounts/{id}/unlock}: lifts the lock left by wrong passwords. */
public record UnlockAccountCommand(@NotNull String actorUsername, @NotNull UserId id) implements Command<AccountView>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("ACCOUNT", id);
    }


}
