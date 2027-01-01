package com.alex.unijourneybackend.modules.student.domain.service;

import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.modules.degree_course.domain.enums.DegreeType;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.student.domain.enums.CareerStatus;
import com.alex.unijourneybackend.modules.student.domain.model.Student;

/**
 * When an account that already has careers can start a new one: no other career may be active, and the new one is a master's degree
 * course or a five-year one the account does not hold yet. What opens a master ({@link #opensMaster}) may also be a degree of
 * another university, which the application checks. The first career of an account (the registration) is not checked here.
 */
public final class CareerEnrollmentPolicy {

    private CareerEnrollmentPolicy() {}

    /**
     * @param careers the account's careers, each with the type of its degree course
     * @param target the degree course of the new career
     * @param targetType its type (bachelor, master, ...)
     */
    public static void check(Map<Student, DegreeType> careers, DegreeCourseId target, DegreeType targetType) {
        Objects.requireNonNull(targetType, "targetType must not be null");
        if (!canEnroll(careers))
            throw new StateConflictException("The student is already enrolled in a degree course: complete it first.");
        if (!targetType.isSecondLevel())
            throw new StateConflictException("After a degree, a student can only enroll in a master degree course.");
        if (careers.keySet().stream().anyMatch(career -> career.hasGraduatedFrom(target)))
            throw new StateConflictException("The student has already been enrolled in this degree course.");
    }

    /** True if the account can start a new career now. */
    public static boolean canEnroll(Map<Student, DegreeType> careers) {
        return Objects.requireNonNull(careers, "careers must not be null").keySet().stream().noneMatch(Student::isActive);
    }

    /** The types of the degrees awarded here. A degree course that no longer exists has none. */
    public static Set<DegreeType> degreesHeld(Map<Student, DegreeType> careers) {
        return careers.entrySet().stream()
            .filter(career -> career.getKey().getStatus() == CareerStatus.GRADUATED && career.getValue() != null)
            .map(Map.Entry::getValue)
            .collect(Collectors.toSet());
    }

    /** A bachelor's degree opens the master's courses, and so does a five-year one. */
    public static boolean opensMaster(Collection<DegreeType> degrees) {
        return degrees.contains(DegreeType.BACHELOR) || degrees.contains(DegreeType.SINGLE_CYCLE);
    }
}
