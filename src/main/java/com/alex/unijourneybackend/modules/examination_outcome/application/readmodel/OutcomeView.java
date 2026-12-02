package com.alex.unijourneybackend.modules.examination_outcome.application.readmodel;

import java.util.Set;

import com.alex.unijourneybackend.modules.examination_appeal.application.readmodel.AppealView;

/**
 * An outcome as seen by its student.
 *
 * @param accepted true once the student has closed it (accepted, refused or acknowledged)
 */
public record OutcomeView(
    Long id,
    String register,
    AppealView appeal,
    int grade,
    boolean present,
    boolean withHonors,
    boolean accepted,
    String message,
    Set<OutcomeAction> actions
) {

    public OutcomeView {
        actions = actions == null ? Set.of() : Set.copyOf(actions);
    }

    public boolean allows(OutcomeAction action) {
        return actions.contains(action);
    }
}
