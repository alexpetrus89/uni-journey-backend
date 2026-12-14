package com.alex.unijourneybackend.infrastructure.system.application;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** {@code POST /api/v1/system/restart}: checks the system PIN, then stops this instance so that its supervisor starts it again. */
public record RestartApplicationCommand(

    @NotBlank(message = "The system PIN is required")
    @Pattern(regexp = "\\d{6}", message = "The system PIN has 6 digits")
    String pin
) implements Command<Void>, Audited {

    /** The PIN never reaches a log line. */
    @Override
    public String toString() {
        return "RestartApplicationCommand[pin=******]";
    }


    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("APPLICATION", null);
    }


}
