package com.alex.unijourneybackend.modules.student.domain.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import com.alex.unijourneybackend.common.events.domain.model.DomainEvent;
import com.alex.unijourneybackend.common.events.domain.model.HasDomainEvents;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.student.domain.event.StudyPlanUpdatedEvent;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/**
 * Student profile of an account: register, degree course and study plan.
 * <p>
 * It is keyed by the account id ({@link #getId()}) and references the account only by id: the
 * person's data (names, e-mail) belong to the user module.
 */
public class Student implements HasDomainEvents {

    private static final String REGISTER_NULL_MESSAGE = "register must not be null";
    private static final String DEGREE_COURSE_ID_NULL_MESSAGE = "degreeCourseId must not be null";
    private static final String STUDY_PLAN_NULL_MESSAGE = "studyPlan must not be null";

    private final UserId id;
    private Register register;
    private DegreeCourseId degreeCourseId;
    private final StudyPlan studyPlan;
    private final List<DomainEvent> domainEvents = new ArrayList<>();

    /** New student profile of the account {@code accountId}. */
    public Student(UserId accountId, Register register, DegreeCourseId degreeCourseId, StudyPlan studyPlan) {
        this.id = Objects.requireNonNull(accountId, "accountId must not be null");
        this.register = Objects.requireNonNull(register, REGISTER_NULL_MESSAGE);
        this.degreeCourseId = Objects.requireNonNull(degreeCourseId, DEGREE_COURSE_ID_NULL_MESSAGE);
        this.studyPlan = Objects.requireNonNull(studyPlan, STUDY_PLAN_NULL_MESSAGE);
    }

    /** Reconstruction from persistence. */
    public static Student restore(UserId accountId, Register register, DegreeCourseId degreeCourseId, StudyPlan studyPlan) {
        return new Student(accountId, register, degreeCourseId, studyPlan);
    }

    /** The id of the account this profile belongs to. */
    public UserId getId() { return id; }
    public Register getRegister() { return register; }
    public DegreeCourseId getDegreeCourseId() { return degreeCourseId; }
    public StudyPlan getStudyPlan() { return studyPlan; }

    public void changeRegister(Register register) {
        this.register = Objects.requireNonNull(register, REGISTER_NULL_MESSAGE);
    }

    public void changeDegreeCourse(DegreeCourseId degreeCourseId) {
        this.degreeCourseId = Objects.requireNonNull(degreeCourseId, DEGREE_COURSE_ID_NULL_MESSAGE);
    }

    /**
     * A removed student profile added again: the register stays (it is referenced by the exam
     * history), degree course and study plan start over.
     */
    public void reenroll(DegreeCourseId degreeCourseId, String ordering, Set<CourseId> courseIds) {
        changeDegreeCourse(degreeCourseId);
        studyPlan.reset(ordering, courseIds);
    }

    public void changeStudyPlanOrdering(String ordering) { studyPlan.changeOrdering(ordering); }
    public void addCourseToStudyPlan(CourseId courseId) { studyPlan.addCourse(courseId); }
    public void removeCourseFromStudyPlan(CourseId courseId) { studyPlan.removeCourse(courseId); }
    public boolean hasCourseInStudyPlan(CourseId courseId) { return studyPlan.containsCourse(courseId); }

    /**
     * @param username the account's username, the recipient of the notification
     */
    public void swapCourseInStudyPlan(
        CourseId courseToRemove,
        CourseId courseToAdd,
        int yearOfStudy,
        String courseRemoved,
        String courseAdded,
        String username
    ) {
        Objects.requireNonNull(courseToRemove, "Course to remove cannot be null");
        Objects.requireNonNull(courseToAdd, "Course to add cannot be null");
        Objects.requireNonNull(courseRemoved, "Removed course name cannot be null");
        Objects.requireNonNull(courseAdded, "Added course name cannot be null");

        if (!studyPlan.containsCourse(courseToRemove))
            throw new IllegalArgumentException("Course to remove does not belong to the study plan.");

        if (studyPlan.containsCourse(courseToAdd))
            throw new IllegalArgumentException("Course to add already belongs to the study plan.");

        studyPlan.replaceCourse(courseToRemove, courseToAdd, yearOfStudy);

        registerEvent(StudyPlanUpdatedEvent.create(UUID.randomUUID(), username, id.toString(), courseRemoved, courseAdded));
    }

    // =========================
    // Domain events
    // =========================
    private void registerEvent(DomainEvent event) { domainEvents.add(Objects.requireNonNull(event)); }
    @Override
    public List<DomainEvent> getDomainEvents() { return Collections.unmodifiableList(domainEvents); }
    @Override
    public void clearEvents() { domainEvents.clear(); }

    @Override
    public boolean equals(Object object) {
        return this == object || (object instanceof Student student && id.equals(student.id));
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }


}
