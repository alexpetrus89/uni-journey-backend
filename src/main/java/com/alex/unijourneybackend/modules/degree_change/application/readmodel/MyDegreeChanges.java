package com.alex.unijourneybackend.modules.degree_change.application.readmodel;

import java.util.List;

/** @param mayAsk whether the student may write a new request now */
public record MyDegreeChanges(List<DegreeChangeView> requests, boolean mayAsk) {

    public MyDegreeChanges {
        requests = List.copyOf(requests);
    }
}
