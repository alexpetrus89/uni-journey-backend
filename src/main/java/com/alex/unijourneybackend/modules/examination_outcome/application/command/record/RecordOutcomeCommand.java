package com.alex.unijourneybackend.modules.examination_outcome.application.command.record;

import java.util.Map;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.examination_outcome.application.readmodel.AppealOutcomeRow;

/**
 * Il docente registra (o corregge, finché lo studente non ha deciso) il risultato
 * di uno studente prenotato a un suo appello.
 */
public record RecordOutcomeCommand(
    String username,
    Long appealId,
    String register,
    boolean present,
    int grade,
    boolean withHonors
) implements Command<AppealOutcomeRow>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("APPEAL", appealId);
    }

    @Override
    public Map<String, String> auditDetails() {
        return Map.of("register", String.valueOf(register));
    }
}
