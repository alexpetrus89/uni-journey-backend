package com.alex.unijourneybackend.modules.curriculum.application.readmodel;

import java.time.Instant;
import java.util.List;

import com.alex.unijourneybackend.modules.course.domain.enums.CourseActivity;
import com.alex.unijourneybackend.modules.degree_course.domain.enums.DegreeType;

/** What the professor who looks after the curricula of a degree course works with: its courses, its curricula, their drafts. */
public record CurriculumDeskView(
    String degreeCourse,
    DegreeType graduationClass,
    int duration,
    List<Course> courses,
    List<Published> curricula,
    List<DraftSummary> drafts
) {

    public CurriculumDeskView {
        courses = List.copyOf(courses);
        curricula = List.copyOf(curricula);
        drafts = List.copyOf(drafts);
    }

    /** @param semester the one in which the lectures end */
    public record Course(String id, String name, int cfu, int yearOfStudy, int semester, CourseActivity activity) {}

    /**
     * @param withdrawable false for the last one still offered
     * @param hasDraft     somebody is changing it
     */
    public record Published(String id, String name, String description, int cfu, boolean offered, boolean withdrawable, boolean hasDraft) {}

    /** @param revision true when it changes a published curriculum, false for a new one */
    public record DraftSummary(String id, String name, Instant updatedAt, boolean revision) {}
}
