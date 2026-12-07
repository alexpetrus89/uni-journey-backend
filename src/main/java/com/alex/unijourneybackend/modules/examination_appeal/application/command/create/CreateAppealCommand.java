package com.alex.unijourneybackend.modules.examination_appeal.application.command.create;

import java.time.LocalDate;
import java.util.Map;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.examination_appeal.application.readmodel.AppealView;

/**
 * Il docente autenticato pubblica un nuovo appello per uno dei suoi corsi.
 *
 * @param username    principal name del docente
 * @param courseId    id del corso (UUID)
 * @param date        data dell'appello (futura)
 * @param description descrizione facoltativa (aula, modalità, ...)
 */
public record CreateAppealCommand(String username, String courseId, LocalDate date, String description)
    implements Command<AppealView>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("COURSE", courseId);
    }

    @Override
    public Map<String, String> auditDetails() {
        return Map.of("date", String.valueOf(date));
    }
}
