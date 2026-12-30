package com.alex.unijourneybackend.modules.student.domain.service;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.modules.degree_course.domain.enums.DegreeType;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.student.domain.enums.CareerStatus;
import com.alex.unijourneybackend.modules.student.domain.model.Student;

/**
 * When an account that already has careers can start a new one.
 * <p>
 * Today the only new career is a master degree after a bachelor: no other career may be active,
 * a bachelor career must be completed and the account must not have graduated from that master
 * already. The first career of an account (the registration) is not checked here.
 */
public final class CareerEnrollmentPolicy {

    private CareerEnrollmentPolicy() {}

    /**
     * @param careers the account's careers, each with the type of its degree course
     * @param target the degree course of the new career
     * @param targetType its type (bachelor, master, ...)
     */
    public static void check(Map<Student, DegreeType> careers, DegreeCourseId target, DegreeType targetType) {
        Optional<String> refusal = refusal(careers, target, targetType);
        if (refusal.isPresent()) throw new StateConflictException(refusal.get());
    }

    /** True if the account can enroll in some master degree now. */
    public static boolean canEnrollInMaster(Map<Student, DegreeType> careers) {
        return refusal(careers, null, DegreeType.MASTER).isEmpty();
    }

    private static Optional<String> refusal(Map<Student, DegreeType> careers, DegreeCourseId target, DegreeType targetType) {
        Objects.requireNonNull(careers, "careers must not be null");
        Objects.requireNonNull(targetType, "targetType must not be null");

        if (careers.entrySet().stream().anyMatch(career -> career.getKey().isActive()))
            return Optional.of("The student is already enrolled in a degree course: complete it first.");
        if (targetType != DegreeType.MASTER)
            return Optional.of("After a degree, a student can only enroll in a master degree course.");
        boolean bachelorCompleted = careers
            .entrySet()
            .stream()
            .anyMatch(career -> career.getKey().getStatus() == CareerStatus.GRADUATED && career.getValue() == DegreeType.BACHELOR);
        if (!bachelorCompleted)
            return Optional.of("Enrolling in a master degree course requires a bachelor degree.");
        if (target != null && careers.keySet().stream().anyMatch(career ->
            career.getStatus() == CareerStatus.GRADUATED && career.getDegreeCourseId().equals(target)))
            return Optional.of("The student has already been enrolled in this degree course.");
        return Optional.empty();
    }


}
