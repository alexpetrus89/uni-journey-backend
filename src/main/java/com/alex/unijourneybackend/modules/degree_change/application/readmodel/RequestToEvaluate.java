package com.alex.unijourneybackend.modules.degree_change.application.readmodel;

/** A row of the professor's list. */
public record RequestToEvaluate(DegreeChangeView request, String firstName, String lastName) {}
