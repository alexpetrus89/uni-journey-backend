package com.alex.unijourneybackend.modules.course.application.readmodel;

import java.util.List;

/**
 * Who teaches a course, for the administrator.
 *
 * @param professor the course's professor (of an integrated course, the coordinator), null if none
 * @param modules   the modules of an integrated course, empty for a course examined as a whole
 */
public record CourseAssignmentView(
    String id,
    String name,
    String type,
    Integer cfu,
    Integer yearOfStudy,
    Professor professor,
    List<Module> modules
) {

    public CourseAssignmentView {
        modules = modules == null ? List.of() : List.copyOf(modules);
    }

    /**
     * @param firstName null, like {@code lastName}, when the profile was removed: the course still
     *                  refers to the code and needs another professor
     */
    public record Professor(String professorCode, String firstName, String lastName, boolean active) {}

    /** A module of an integrated course, with its own professor (null if none). */
    public record Module(String id, String name, Integer cfu, Professor professor) {}
}
