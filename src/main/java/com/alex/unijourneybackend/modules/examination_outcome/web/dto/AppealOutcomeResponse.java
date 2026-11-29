package com.alex.unijourneybackend.modules.examination_outcome.web.dto;

/**
 * Riga del verbale d'esame vista dal docente: uno studente prenotato e il suo esito
 * (assente finché non viene registrato).
 */
public record AppealOutcomeResponse(
    String register,
    String firstName,
    String lastName,
    Long outcomeId,
    boolean graded,
    boolean present,
    int grade,
    boolean withHonors,
    boolean resolved,
    String message
) {}
