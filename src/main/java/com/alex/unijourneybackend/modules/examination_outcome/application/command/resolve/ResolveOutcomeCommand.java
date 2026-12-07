package com.alex.unijourneybackend.modules.examination_outcome.application.command.resolve;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.examination_outcome.application.readmodel.OutcomeView;

/**
 * Chiude una decisione dello studente su un outcome già valutato — sia esso
 * il rifiuto di un voto sufficiente, o la conferma di un esito
 * insufficiente/assente. L'outcome NON viene cancellato: resta nello
 * storico con {@code accepted = true} e il messaggio indicato.
 *
 * @param username il principal name dello studente autenticato
 * @param id       l'id dell'outcome
 * @param message  motivazione/etichetta della chiusura (es. "Refused by the student")
 */
public record ResolveOutcomeCommand(String username, Long id, String message) implements Command<OutcomeView>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("OUTCOME", id);
    }
}
