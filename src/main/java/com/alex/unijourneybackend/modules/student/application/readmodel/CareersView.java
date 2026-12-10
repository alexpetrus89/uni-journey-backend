package com.alex.unijourneybackend.modules.student.application.readmodel;

import java.util.List;
import java.util.Set;

/**
 * The careers of a student, newest first, with what the caller may do now.
 *
 * @param actions {@link CareerAction#ENROLL} when the student can start a master degree
 */
public record CareersView(List<CareerView> careers, Set<CareerAction> actions) {}
