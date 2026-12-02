package com.alex.unijourneybackend.modules.examination_outcome.application.readmodel;

import java.util.Set;

/** One row of an appeal report as seen by its professor: a booked student and his outcome, if any. */
public record AppealOutcomeRow(
    Long appealId,
    String register,
    String firstName,
    String lastName,
    Long outcomeId,
    boolean graded,
    boolean present,
    int grade,
    boolean withHonors,
    boolean resolved,
    String message,
    Set<OutcomeAction> actions
) {

    public AppealOutcomeRow {
        actions = actions == null ? Set.of() : Set.copyOf(actions);
    }

    public boolean allows(OutcomeAction action) {
        return actions.contains(action);
    }
}
