package com.alex.unijourneybackend.modules.student.application.api;

import java.util.List;

import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.student.domain.model.Student;

/** The empty places of a study plan and the courses that can fill them, for who counts exams passed elsewhere. */
public interface ElectivePlaces {

    /**
     * The courses a curriculum lists for the places still empty, each once. A free choice lists none: every course of the university
     * could fill it, and the student says which.
     */
    List<Option> options(Student career);

    /**
     * Puts each course in an empty place of the plan and saves it.
     *
     * @throws com.alex.unijourneybackend.common.domain.exception.StateConflictException when the places are not enough
     */
    void place(Student career, List<Course> chosen, String username);

    record Option(Course course, int yearOfStudy) {}
}
