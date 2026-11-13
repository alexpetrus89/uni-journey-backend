package com.alex.unijourneybackend.modules.student.domain.model;

import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

import com.alex.unijourneybackend.common.domain.exception.InvalidDomainStateException;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.study_plan.domain.event.StudyPlanUpdatedEvent;
import com.alex.unijourneybackend.modules.study_plan.domain.model.StudyPlan;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.model.UserSnapshot;
import com.alex.unijourneybackend.modules.user.domain.valueobject.Address;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.TaxCode;

public class Student extends User {

    private static final String REGISTER_NULL_MESSAGE = "register must not be null";
    private static final String DEGREE_COURSE_ID_NULL_MESSAGE = "degreeCourseId must not be null";

    private Register register;
    private DegreeCourseId degreeCourseId;
    private final StudyPlan studyPlan;

    // Creazione di un nuovo studente: il ruolo è sempre STUDENT
    public Student(
        String username,
        String firstName,
        String lastName,
        LocalDate dob,
        TaxCode taxCode, Address address,
        Register register,
        DegreeCourseId degreeCourseId,
        StudyPlan studyPlan
    ) {
        super(username, firstName, lastName, dob, taxCode, RoleType.STUDENT, address);
        this.register = Objects.requireNonNull(register, REGISTER_NULL_MESSAGE);
        this.degreeCourseId = Objects.requireNonNull(degreeCourseId, DEGREE_COURSE_ID_NULL_MESSAGE);
        this.studyPlan = Objects.requireNonNull(studyPlan, "studyPlan must not be null");
    }

    // Ricostruzione dalla persistenza
    private Student(UserSnapshot snapshot, Register register, DegreeCourseId degreeCourseId, StudyPlan studyPlan) {
        super(validateStudentSnapshot(snapshot));
        this.register = Objects.requireNonNull(register, REGISTER_NULL_MESSAGE);
        this.degreeCourseId = Objects.requireNonNull(degreeCourseId, DEGREE_COURSE_ID_NULL_MESSAGE);
        this.studyPlan = Objects.requireNonNull(studyPlan, "studyPlan must not be null");
    }

    private static UserSnapshot validateStudentSnapshot(UserSnapshot snapshot) {
        if (snapshot.role() != RoleType.STUDENT)
            throw new InvalidDomainStateException("User [%s] is stored as student but has role %s".formatted(snapshot.username(), snapshot.role()));
        return snapshot;
    }

    public static Student restore(
        UserSnapshot snapshot,
        Register register,
        DegreeCourseId degreeCourseId,
        StudyPlan studyPlan
    ) {
        return new Student(snapshot, register, degreeCourseId, studyPlan);
    }

    public Register getRegister() { return register; }
    public DegreeCourseId getDegreeCourseId() { return degreeCourseId; }
    public StudyPlan getStudyPlan() { return studyPlan; }

    public void changeRegister(Register register) {
        this.register = Objects.requireNonNull(register, REGISTER_NULL_MESSAGE);
    }

    public void changeDegreeCourse(DegreeCourseId degreeCourseId) {
        this.degreeCourseId = Objects.requireNonNull(degreeCourseId, DEGREE_COURSE_ID_NULL_MESSAGE);
    }

    public void changeStudyPlanOrdering(String ordering) { studyPlan.changeOrdering(ordering); }
    public void addCourseToStudyPlan(CourseId courseId) { studyPlan.addCourse(courseId); }
    public void removeCourseFromStudyPlan(CourseId courseId) { studyPlan.removeCourse(courseId); }
    public boolean hasCourseInStudyPlan(CourseId courseId) { return studyPlan.containsCourse(courseId); }

    public void swapCourseInStudyPlan(
        CourseId courseToRemove,
        CourseId courseToAdd,
        String courseRemoved,
        String courseAdded
    ) {
        Objects.requireNonNull(courseToRemove, "Course to remove cannot be null");
        Objects.requireNonNull(courseToAdd, "Course to add cannot be null");
        Objects.requireNonNull(courseRemoved, "Removed course name cannot be null");
        Objects.requireNonNull(courseAdded, "Added course name cannot be null");

        if (!studyPlan.containsCourse(courseToRemove))
            throw new IllegalArgumentException("Course to remove does not belong to the study plan.");

        if (studyPlan.containsCourse(courseToAdd))
            throw new IllegalArgumentException("Course to add already belongs to the study plan.");

        studyPlan.removeCourse(courseToRemove);
        studyPlan.addCourse(courseToAdd);

        registerEvent(StudyPlanUpdatedEvent.create(UUID.randomUUID() , getUsername(), getId().toString(), courseRemoved, courseAdded));
    }

    @Override
    public boolean equals(Object object) {
        if (this == object) return true;
        if (!(object instanceof Student student)) return false;
        return super.equals(object)
            && Objects.equals(register, student.register)
            && Objects.equals(degreeCourseId, student.degreeCourseId)
            && Objects.equals(studyPlan, student.studyPlan);
    }

    @Override
    public int hashCode() {
        return Objects.hash(super.hashCode(), register, degreeCourseId, studyPlan);
    }


}