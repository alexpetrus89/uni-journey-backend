package com.alex.unijourneybackend.modules.account.application.command.removeprofile;

import java.util.Map;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.account.application.readmodel.AccountView;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** An administrator removes a profile of another account (never the last one: 409 LAST_PROFILE). */
public record RemoveAccountProfileCommand(
    @NotBlank String actorUsername,
    @NotNull UserId accountId,
    @NotNull RoleType role
) implements Command<AccountView>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("ACCOUNT", accountId);
    }

    @Override
    public Map<String, String> auditDetails() {
        return Map.of("role", String.valueOf(role));
    }
}
