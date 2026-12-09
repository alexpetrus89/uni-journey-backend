package com.alex.unijourneybackend.modules.account.application.command.setpassword;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.account.application.readmodel.AccountView;
import com.alex.unijourneybackend.modules.password_policy.application.validation.ValidPassword;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * {@code PUT /api/v1/accounts/{id}/password}: an administrator sets the password of someone else's
 * account (same policy and history as any change); the account is also unlocked.
 */
public record SetAccountPasswordCommand(
    @NotNull String actorUsername,
    @NotNull UserId id,
    @NotBlank(message = "Password is required") @ValidPassword String password
) implements Command<AccountView>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("ACCOUNT", id);
    }

    /** Never log the password. */
    @Override
    public String toString() {
        return "SetAccountPasswordCommand[actorUsername=" + actorUsername + ", id=" + id + ", password=***]";
    }


}
