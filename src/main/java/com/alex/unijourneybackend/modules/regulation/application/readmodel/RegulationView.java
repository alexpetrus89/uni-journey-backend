package com.alex.unijourneybackend.modules.regulation.application.readmodel;

import com.alex.unijourneybackend.modules.regulation.domain.model.Regulation;

/** A regulation for the administrator. Only one still to begin can be changed or deleted. */
public record RegulationView(Regulation regulation, long version, State state) {

    public enum State { PAST, IN_FORCE, TO_COME }

    public boolean canChange() { return state == State.TO_COME; }
}
