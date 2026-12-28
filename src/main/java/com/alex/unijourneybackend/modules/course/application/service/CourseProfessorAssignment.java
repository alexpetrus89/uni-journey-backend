package com.alex.unijourneybackend.modules.course.application.service;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.domain.exception.ConflictOfInterestException;
import com.alex.unijourneybackend.common.events.application.port.out.DomainEventPublisher;
import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.application.port.out.ProfessorStudyPlanPort;
import com.alex.unijourneybackend.modules.course.domain.event.CourseProfessorChangedEvent;
import com.alex.unijourneybackend.modules.course.domain.event.CourseProfessorChangedEvent.Role;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseModuleId;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorRepositoryPort;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;

/**
 * Assigns the professor of a course or of one of its modules. Every caller of
 * {@link Course#assignProfessor} and {@link Course#assignModuleProfessor} goes through here: the
 * professor must have a live profile, and one who is also a student cannot teach a course of their
 * own study plan.
 * <p>
 * Appeals already scheduled keep the professor who created them (a snapshot in the appeal): the
 * new professor holds the next ones. Both professors are told ({@link CourseProfessorChangedEvent}).
 */
@Service
public class CourseProfessorAssignment {

    private final CourseRepositoryPort port;
    private final ProfessorRepositoryPort professors;
    private final ProfessorStudyPlanPort studyPlans;
    private final DomainEventPublisher publisher;

    public CourseProfessorAssignment(
        CourseRepositoryPort port,
        ProfessorRepositoryPort professors,
        ProfessorStudyPlanPort studyPlans,
        DomainEventPublisher publisher
    ) {
        this.port = port;
        this.professors = professors;
        this.studyPlans = studyPlans;
        this.publisher = publisher;
    }

    /**
     * @param moduleId      the module of an integrated course, null for the course itself (of an
     *                      integrated course, its coordinator)
     * @param professorCode the new professor, null to leave the course or module without one
     * @throws NoSuchElementException      if the course, the module or the professor does not exist
     * @throws ConflictOfInterestException if the course is in the professor's own study plan
     */
    @Transactional
    public Course assign(CourseId courseId, CourseModuleId moduleId, ProfessorCode professorCode) {
        Course course = port.findById(Objects.requireNonNull(courseId, "courseId must not be null"))
            .orElseThrow(() -> new NoSuchElementException("Course with id '%s' not found.".formatted(courseId)));

        if (professorCode != null) requireEligible(professorCode, course);

        ProfessorCode previous = moduleId == null ? course.getProfessorCode() : course.requireModule(moduleId).professorCode();

        if (moduleId == null) course.assignProfessor(professorCode);
        else course.assignModuleProfessor(moduleId, professorCode);
        Course saved = port.save(course);
        if (!Objects.equals(previous, professorCode)) publishChange(course, moduleId, previous, professorCode);
        return saved;
    }

    private void publishChange(Course course, CourseModuleId moduleId, ProfessorCode previous, ProfessorCode current) {
        UUID previousId = accountOf(previous);
        UUID currentId = accountOf(current);
        if (previousId == null && currentId == null) return;   // the previous professor's profile was removed: nobody to tell
        Role role;
        if (moduleId != null) role = Role.MODULE;
        else role = course.isIntegrated() ? Role.COORDINATOR : Role.TEACHER;
        publisher.publish(List.of(CourseProfessorChangedEvent.create(
            course.getName(),
            moduleId == null ? null : course.requireModule(moduleId).name(),
            role, previousId, currentId)));
    }

    private UUID accountOf(ProfessorCode code) {
        return code == null ? null : professors.findByProfessorCode(code).map(professor -> professor.getId().id()).orElse(null);
    }

    private void requireEligible(ProfessorCode professorCode, Course course) {
        if (professors.findByProfessorCode(professorCode).isEmpty())
            throw new NoSuchElementException("Professor with code '%s' not found.".formatted(professorCode));
        if (studyPlans.isInOwnStudyPlan(professorCode, course.getId()))
            throw new ConflictOfInterestException(
                "Professor " + professorCode.value() + " has " + course.getName()
                    + " in their own study plan: they cannot teach it.");
    }
}
