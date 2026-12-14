package com.alex.unijourneybackend.modules.admin.application.command.permissions;

import java.util.Set;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.admin.application.readmodel.AdminView;
import com.alex.unijourneybackend.modules.admin.domain.model.AdminPermission;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

import jakarta.validation.constraints.NotNull;

/** {@code PUT /api/v1/admins/{id}/permissions} (super admin only): the panels the admin may use from now on. */
public record UpdateAdminPermissionsCommand(
    @NotNull UserId id,
    @NotNull(message = "permissions are required (an empty list removes them all)") Set<AdminPermission> permissions
) implements Command<AdminView>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("ACCOUNT", id);
    }
}
