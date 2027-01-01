package com.alex.unijourneybackend.modules.student.application.command.externaldegree;

import java.util.Map;
import java.util.UUID;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.student.application.readmodel.DeclaredDegreeView;

import jakarta.validation.constraints.NotNull;

/**
 * The administration answers on a declared degree.
 *
 * @param reasons why it is not confirmed; null: it is
 * @param version the one read
 */
public record DecideExternalDegreeCommand(@NotNull UUID student, long version, String reasons) implements Command<DeclaredDegreeView>, Audited {

    public static DecideExternalDegreeCommand verify(UUID student, long version) {
        return new DecideExternalDegreeCommand(student, version, null);
    }

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("ACCOUNT", student);
    }

    @Override
    public Map<String, String> auditDetails() {
        return Map.of("externalDegree", reasons == null ? "VERIFIED" : "REJECTED");
    }
}
