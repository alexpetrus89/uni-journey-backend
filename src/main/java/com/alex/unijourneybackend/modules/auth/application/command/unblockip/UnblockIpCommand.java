package com.alex.unijourneybackend.modules.auth.application.command.unblockip;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * {@code POST /api/v1/auth/blocked-ips/{ip}/unblock}: lifts the block on an IP before it expires.
 * Only IPv4/IPv6 characters are accepted, so the value can never be a Redis pattern.
 */
public record UnblockIpCommand(
    @NotBlank @Pattern(regexp = "[0-9A-Fa-f.:]{2,45}") String ip
) implements Command<Void>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("IP", ip);
    }
}
