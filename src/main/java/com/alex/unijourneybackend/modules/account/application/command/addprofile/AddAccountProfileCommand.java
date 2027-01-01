package com.alex.unijourneybackend.modules.account.application.command.addprofile;

import java.util.Map;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.account.application.readmodel.AccountView;
import com.alex.unijourneybackend.modules.user.domain.valueobject.ExternalDegree;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * An administrator adds a profile to another account. For STUDENT {@code degreeCourseName} is
 * required ({@code ordering} defaults to ORD270); PROFESSOR needs no invitation (the admin vouches).
 */
public record AddAccountProfileCommand(
    @NotBlank String actorUsername,
    @NotNull UserId accountId,
    @NotNull RoleType role,
    String degreeCourseName,
    String curriculum,
    String ordering,
    ExternalDegree externalDegree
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
