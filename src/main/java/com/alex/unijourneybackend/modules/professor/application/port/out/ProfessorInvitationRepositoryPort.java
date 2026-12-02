package com.alex.unijourneybackend.modules.professor.application.port.out;

import java.util.Optional;


import com.alex.unijourneybackend.modules.professor.domain.model.ProfessorInvitation;

public interface ProfessorInvitationRepositoryPort {

    void save(ProfessorInvitation invitation);

    /**
     * Cerca l'invito e blocca la riga fino alla fine della transazione corrente, cosi' due
     * registrazioni simultanee con lo stesso codice non possono consumarlo entrambe.
     */
    Optional<ProfessorInvitation> findByCodeHashForUpdate(String codeHash);
}
