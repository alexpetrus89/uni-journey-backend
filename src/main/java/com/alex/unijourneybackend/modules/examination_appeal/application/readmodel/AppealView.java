package com.alex.unijourneybackend.modules.examination_appeal.application.readmodel;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/**
 * Read model of an examination appeal for one viewer.
 *
 * @param module   the module examined when the course is integrated, null otherwise
 * @param opensOn  for a student who cannot sit this exam yet, the first day they can; null otherwise
 * @param missingPrerequisites for a student, the names of the courses to pass before this exam; empty when none
 * @param students booked students, filled only for the professor who manages the appeal
 * @param actions  what the viewer may do now (see {@link AppealAction})
 */
public record AppealView(
    Long id,
    String courseId,
    String course,
    String degreeCourse,
    Integer courseCfu,
    Module module,
    String professorCode,
    String professorFullName,
    String description,
    LocalDate date,
    LocalDate opensOn,
    List<String> missingPrerequisites,
    List<Student> students,
    Set<AppealAction> actions
) {

    public AppealView {
        missingPrerequisites = missingPrerequisites == null ? List.of() : List.copyOf(missingPrerequisites);
        students = students == null ? List.of() : List.copyOf(students);
        actions = actions == null ? Set.of() : Set.copyOf(actions);
    }

    public boolean allows(AppealAction action) {
        return actions.contains(action);
    }

    public record Student(String register, String firstName, String lastName) {}

    /** A module of an integrated course: the appeal examines only this part. */
    public record Module(String id, String name, Integer cfu) {}


}
