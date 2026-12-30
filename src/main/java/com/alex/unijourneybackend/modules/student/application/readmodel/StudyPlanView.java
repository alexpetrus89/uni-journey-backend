package com.alex.unijourneybackend.modules.student.application.readmodel;

import java.util.List;
import java.util.UUID;

/**
 * The student's study plan, ordered by year of study and name.
 *
 * @param curriculum the one the plan was copied from, null without one
 * @param slots      the choices the curriculum leaves to the student; a chosen course is among {@code courses} too
 */
public record StudyPlanView(String ordering, String curriculum, List<StudyPlanCourseView> courses, List<Slot> slots) {

    public StudyPlanView {
        courses = courses == null ? List.of() : List.copyOf(courses);
        slots = slots == null ? List.of() : List.copyOf(slots);
    }

    /**
     * @param options    names of the courses it is limited to; none: a free choice
     * @param course     name of the chosen course, null while the slot is empty
     * @param choosable  the student may choose, or change the course: not once it is in the booklet
     */
    public record Slot(UUID id, int yearOfStudy, int semester, int cfu, List<String> options, String course, boolean choosable) {
        public Slot {
            options = List.copyOf(options);
        }
    }
}
