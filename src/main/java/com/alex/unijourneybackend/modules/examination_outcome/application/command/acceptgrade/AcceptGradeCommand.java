package com.alex.unijourneybackend.modules.examination_outcome.application.command.acceptgrade;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.examination_outcome.application.readmodel.GradeAcceptanceView;

/**
 * @param username  il principal name dello studente autenticato
 * @param outcomeId l'outcome pendente da accettare — tutti i dati
 *                  dell'esame (corso, voto, lode, data) vengono derivati
 *                  da questo outcome lato server, mai dal client
 */
public record AcceptGradeCommand(String username, Long outcomeId) implements Command<GradeAcceptanceView>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("OUTCOME", outcomeId);
    }
}
