package com.alex.unijourneybackend.modules.student.application.command.externaldegree;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.student.application.readmodel.MyExternalDegree;
import com.alex.unijourneybackend.modules.user.domain.valueobject.ExternalDegree;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** The student corrects the degree they declared, until it is verified. */
public record CorrectExternalDegreeCommand(@NotBlank String username, @NotNull ExternalDegree degree) implements Command<MyExternalDegree>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("ACCOUNT", username);
    }
}
