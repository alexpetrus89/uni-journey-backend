package com.alex.unijourneybackend.modules.examination_appeal.application.readmodel;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/**
 * Read model of an examination appeal for one viewer.
 *
 * @param students booked students, filled only for the professor who manages the appeal
 * @param actions  what the viewer may do now (see {@link AppealAction})
 */
public record AppealView(
    Long id,
    String courseId,
    String course,
    String degreeCourse,
    Integer courseCfu,
    String professorCode,
    String professorFullName,
    String description,
    LocalDate date,
    List<Student> students,
    Set<AppealAction> actions
) {

    public AppealView {
        students = students == null ? List.of() : List.copyOf(students);
        actions = actions == null ? Set.of() : Set.copyOf(actions);
    }

    public boolean allows(AppealAction action) {
        return actions.contains(action);
    }

    public record Student(String register, String firstName, String lastName) {}


}
