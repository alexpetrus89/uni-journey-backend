package com.alex.unijourneybackend.modules.student.domain.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.common.events.domain.model.DomainEvent;
import com.alex.unijourneybackend.common.events.domain.model.HasDomainEvents;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.student.domain.enums.CareerStatus;
import com.alex.unijourneybackend.modules.student.domain.event.StudyPlanUpdatedEvent;
import com.alex.unijourneybackend.modules.student.domain.valueobject.CareerId;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Graduation;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/**
 * A student career of an account: one enrollment in a degree course, with its register, study
 * plan and (in the booklet, keyed by register) exams.
 * <p>
 * An account can have several careers over time (a master after the bachelor), at most one
 * {@link CareerStatus#ACTIVE active}. {@link #getId()} is the account id, which is how the rest of
 * the application addresses "the student"; {@link #getCareerId()} tells the careers apart.
 * The account is referenced only by id: the person's data (names, e-mail) belong to the user module.
 */
public class Student implements HasDomainEvents {

    /** Longest course of study in years: nobody can start from a later year. */
    public static final int MAX_ENTRY_YEAR = 6;

    private static final String REGISTER_NULL_MESSAGE = "register must not be null";
    private static final String DEGREE_COURSE_ID_NULL_MESSAGE = "degreeCourseId must not be null";
    private static final String STUDY_PLAN_NULL_MESSAGE = "studyPlan must not be null";

    private final UserId id;
    private final CareerId careerId;
    private final LocalDate enrolledOn;
    private CareerStatus status;
    private Graduation graduation;
    private LocalDate transferredOn;
    private final int entryYear;
    private Register register;
    private DegreeCourseId degreeCourseId;
    private final StudyPlan studyPlan;
    private final List<DomainEvent> domainEvents = new ArrayList<>();

    /** New active career of the account {@code accountId}, enrolled today. */
    public Student(UserId accountId, Register register, DegreeCourseId degreeCourseId, StudyPlan studyPlan) {
        this(accountId, register, degreeCourseId, studyPlan, LocalDate.now());
    }

    /** New active career of the account {@code accountId}, enrolled on {@code enrolledOn}. */
    public Student(UserId accountId, Register register, DegreeCourseId degreeCourseId, StudyPlan studyPlan, LocalDate enrolledOn) {
        this(CareerId.newId(), accountId, register, degreeCourseId, studyPlan, enrolledOn, 1, CareerStatus.ACTIVE, null, null);
    }

    private Student(
        CareerId careerId,
        UserId accountId,
        Register register,
        DegreeCourseId degreeCourseId,
        StudyPlan studyPlan,
        LocalDate enrolledOn,
        int entryYear,
        CareerStatus status,
        Graduation graduation,
        LocalDate transferredOn
    ) {
        this.careerId = Objects.requireNonNull(careerId, "careerId must not be null");
        this.id = Objects.requireNonNull(accountId, "accountId must not be null");
        this.register = Objects.requireNonNull(register, REGISTER_NULL_MESSAGE);
        this.degreeCourseId = Objects.requireNonNull(degreeCourseId, DEGREE_COURSE_ID_NULL_MESSAGE);
        this.studyPlan = Objects.requireNonNull(studyPlan, STUDY_PLAN_NULL_MESSAGE);
        this.enrolledOn = Objects.requireNonNull(enrolledOn, "enrolledOn must not be null");
        this.status = Objects.requireNonNull(status, "status must not be null");
        if ((status == CareerStatus.GRADUATED) != (graduation != null))
            throw new IllegalArgumentException("A career has a graduation if and only if it is GRADUATED");
        if ((status == CareerStatus.TRANSFERRED) != (transferredOn != null))
            throw new IllegalArgumentException("A career has a transfer date if and only if it is TRANSFERRED");
        if (entryYear < 1 || entryYear > MAX_ENTRY_YEAR)
            throw new IllegalArgumentException("entryYear must be between 1 and " + MAX_ENTRY_YEAR);
        this.graduation = graduation;
        this.transferredOn = transferredOn;
        this.entryYear = entryYear;
    }

    /** New active career of a student who comes from another degree course: it may start from a later year. */
    public static Student transferredIn(
        UserId accountId, Register register, DegreeCourseId degreeCourseId, StudyPlan studyPlan, LocalDate enrolledOn, int entryYear
    ) {
        return new Student(CareerId.newId(), accountId, register, degreeCourseId, studyPlan, enrolledOn, entryYear, CareerStatus.ACTIVE, null, null);
    }

    /** Reconstruction from persistence. */
    public static Student restore(
        CareerId careerId,
        UserId accountId,
        Register register,
        DegreeCourseId degreeCourseId,
        StudyPlan studyPlan,
        LocalDate enrolledOn,
        int entryYear,
        CareerStatus status,
        Graduation graduation,
        LocalDate transferredOn
    ) {
        return new Student(careerId, accountId, register, degreeCourseId, studyPlan, enrolledOn, entryYear, status, graduation, transferredOn);
    }

    /** The id of the account this profile belongs to. */
    public UserId getId() { return id; }
    public CareerId getCareerId() { return careerId; }
    public LocalDate getEnrolledOn() { return enrolledOn; }
    /** Year of course the career started from: 1, or later after a change of degree course. */
    public int getEntryYear() { return entryYear; }
    /**
     * The day from which the years of course are counted: the enrollment or, for who started from a later
     * year, the same day as many years before.
     */
    public LocalDate getYearsCountedFrom() { return enrolledOn.minusYears(entryYear - 1L); }
    public CareerStatus getStatus() { return status; }
    public Optional<Graduation> getGraduation() { return Optional.ofNullable(graduation); }
    /** When the student left for another degree course, empty for the other careers. */
    public Optional<LocalDate> getTransferredOn() { return Optional.ofNullable(transferredOn); }
    public Register getRegister() { return register; }

    // =========================
    // Career
    // =========================

    /** The career is open: the student can book appeals and change the study plan. */
    public boolean isActive() { return status == CareerStatus.ACTIVE; }

    /** This career ended with the degree of this degree course: nobody takes the same degree twice. */
    public boolean hasGraduatedFrom(DegreeCourseId degreeCourse) {
        return status == CareerStatus.GRADUATED && degreeCourseId.equals(degreeCourse);
    }

    public void assertActive() {
        if (!isActive()) throw new StateConflictException(status == CareerStatus.TRANSFERRED
            ? "This career is closed: the student moved to another degree course."
            : "This career is closed: the degree has already been awarded.");
    }

    /** Every course of the study plan has been passed and no elective is still to choose, so the degree can be awarded. */
    public boolean hasPassedWholePlan(Set<CourseId> passedCourseIds) {
        Objects.requireNonNull(passedCourseIds, "passedCourseIds must not be null");
        return !studyPlan.getCourseIds().isEmpty() && studyPlan.isComplete() && passedCourseIds.containsAll(studyPlan.getCourseIds());
    }

    /** The degree can be awarded now: active career with every course of the plan passed. */
    public boolean canGraduate(Set<CourseId> passedCourseIds) {
        return isActive() && hasPassedWholePlan(passedCourseIds);
    }

    /** Awards the degree and closes the career. */
    public void graduate(Graduation graduation, Set<CourseId> passedCourseIds) {
        Objects.requireNonNull(graduation, "graduation must not be null");
        assertActive();
        if (!hasPassedWholePlan(passedCourseIds))
            throw new StateConflictException("The degree can be awarded only when every elective is chosen and every course of the study plan has been passed.");
        if (graduation.date().isBefore(enrolledOn))
            throw new IllegalArgumentException("The graduation date cannot precede the enrollment.");
        this.status = CareerStatus.GRADUATED;
        this.graduation = graduation;
    }

    /** Closes the career because the student moves to another degree course. */
    public void transferOut(LocalDate date) {
        Objects.requireNonNull(date, "date must not be null");
        assertActive();
        this.status = CareerStatus.TRANSFERRED;
        this.transferredOn = date;
    }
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
    public void reenroll(DegreeCourseId degreeCourseId, StudyPlan freshPlan) {
        assertActive();
        changeDegreeCourse(degreeCourseId);
        studyPlan.startOver(freshPlan);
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
        assertActive();

        if (studyPlan.getCurriculum().isPresent())
            throw new StateConflictException("This study plan follows a curriculum: only its elective courses can be changed, each in its own place.");

        if (!studyPlan.containsCourse(courseToRemove))
            throw new IllegalArgumentException("Course to remove does not belong to the study plan.");

        if (studyPlan.containsCourse(courseToAdd))
            throw new IllegalArgumentException("Course to add already belongs to the study plan.");

        studyPlan.replaceCourse(courseToRemove, courseToAdd, yearOfStudy);

        registerEvent(StudyPlanUpdatedEvent.create(UUID.randomUUID(), username, id.toString(), courseRemoved, courseAdded));
    }

    /**
     * Fills an elective slot of the plan, or changes the course in it.
     *
     * @param courseReplaced name of the course now in the slot, null when it is empty
     * @param username       the account's username, the recipient of the notification about a replaced course
     */
    public void chooseElective(UUID slotId, CourseId course, int cfu, String courseChosen, String courseReplaced, String username) {
        assertActive();
        studyPlan.choose(slotId, course, cfu);
        if (courseReplaced != null)
            registerEvent(StudyPlanUpdatedEvent.create(UUID.randomUUID(), username, id.toString(), courseReplaced, courseChosen));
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
        return this == object || (object instanceof Student student && careerId.equals(student.careerId));
    }

    @Override
    public int hashCode() {
        return careerId.hashCode();
    }


}
