package com.alex.unijourneybackend.modules.course.application.service;

import java.util.NoSuchElementException;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.domain.exception.ConflictOfInterestException;
import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.application.port.out.ProfessorStudyPlanPort;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;

/**
 * Assigns the professor of a course. Every caller of {@link Course#assignProfessor} goes through
 * here: a professor who is also a student cannot teach a course of their own study plan.
 */
@Service
public class CourseProfessorAssignment {

    private final CourseRepositoryPort port;
    private final ProfessorStudyPlanPort studyPlans;

    public CourseProfessorAssignment(CourseRepositoryPort port, ProfessorStudyPlanPort studyPlans) {
        this.port = port;
        this.studyPlans = studyPlans;
    }

    /**
     * @param professorCode the new professor, null to leave the course without one
     * @throws ConflictOfInterestException if the course is in the professor's own study plan
     */
    @Transactional
    public Course assign(CourseId courseId, ProfessorCode professorCode) {
        Course course = port.findById(Objects.requireNonNull(courseId, "courseId must not be null"))
            .orElseThrow(() -> new NoSuchElementException("Course with id '%s' not found.".formatted(courseId)));

        if (professorCode != null && studyPlans.isInOwnStudyPlan(professorCode, courseId))
            throw new ConflictOfInterestException(
                "Professor " + professorCode.value() + " has " + course.getName()
                    + " in their own study plan: they cannot teach it.");

        course.assignProfessor(professorCode);
        return port.save(course);
    }
}
