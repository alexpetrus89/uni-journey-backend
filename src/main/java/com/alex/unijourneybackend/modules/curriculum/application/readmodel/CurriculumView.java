package com.alex.unijourneybackend.modules.curriculum.application.readmodel;

import java.util.List;

/** A curriculum as shown to who has to choose one: courses and slots by year. */
public record CurriculumView(String name, String description, int cfu, List<Course> courses, List<Slot> slots) {

    public CurriculumView {
        courses = List.copyOf(courses);
        slots = List.copyOf(slots);
    }

    /** @param semester the one in which the lectures end */
    public record Course(String name, int cfu, int yearOfStudy, int semester, List<Module> modules) {
        public Course {
            modules = List.copyOf(modules);
        }
    }

    public record Module(String name, int cfu, int semester) {}

    /** @param options names of the courses to choose from; none: a free choice */
    public record Slot(int yearOfStudy, int semester, int cfu, List<String> options) {
        public Slot {
            options = List.copyOf(options);
        }
    }
}
