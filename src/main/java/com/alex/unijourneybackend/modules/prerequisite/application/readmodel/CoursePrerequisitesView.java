package com.alex.unijourneybackend.modules.prerequisite.application.readmodel;

import java.util.List;

/**
 * A course and what comes before its exam, for the administrator.
 *
 * @param semester   when the lectures of the course end; of an integrated one, those of its last module
 * @param candidates the courses that may be added now: the rules stay on this side
 */
public record CoursePrerequisitesView(
    String id,
    String name,
    Integer cfu,
    Integer yearOfStudy,
    int semester,
    List<Item> prerequisites,
    List<Item> candidates
) {

    public CoursePrerequisitesView {
        prerequisites = List.copyOf(prerequisites);
        candidates = List.copyOf(candidates);
    }

    public record Item(String id, String name, Integer yearOfStudy, int semester) {}
}
