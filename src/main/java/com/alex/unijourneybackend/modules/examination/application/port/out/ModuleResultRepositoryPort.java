package com.alex.unijourneybackend.modules.examination.application.port.out;

import java.util.Collection;
import java.util.List;

import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.examination.domain.model.ModuleResult;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

/** Modules of integrated courses passed by the students (partial results, not booklet entries). */
public interface ModuleResultRepositoryPort {

    /**
     * The student's results for one course, any academic year, recorded or not.
     * @param register the student register
     * @param courseId the integrated course
     * @return the results, oldest first
     */
    List<ModuleResult> findByRegisterAndCourseId(Register register, CourseId courseId);

    /**
     * All the student's module results, oldest first.
     * @param register the student register
     * @return the results
     */
    List<ModuleResult> findByRegister(Register register);

    /**
     * Every student's results for one integrated course, any academic year.
     * @param courseId the integrated course
     * @return the results
     */
    List<ModuleResult> findByCourseId(CourseId courseId);

    /**
     * Saves module results (new ones, or ones just recorded in the booklet).
     * @param results the results
     */
    void saveAll(Collection<ModuleResult> results);
}
