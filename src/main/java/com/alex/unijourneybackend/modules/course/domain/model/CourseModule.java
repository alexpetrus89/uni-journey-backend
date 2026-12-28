package com.alex.unijourneybackend.modules.course.domain.model;

import java.util.Objects;

import com.alex.unijourneybackend.common.domain.guard.Guard;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseModuleId;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;

/**
 * A module of an integrated course (e.g. "Tecnologia Meccanica" of "Tecnologia Meccanica e dei
 * Materiali"): taught and examined on its own, by its own professor, but recorded in the booklet
 * only together with the other modules, as the course. Part of the {@link Course} aggregate.
 *
 * @param position      order of the module in its course, from 1
 * @param professorCode the module's professor, null while none is assigned
 */
public record CourseModule(CourseModuleId id, int position, String name, int cfu, ProfessorCode professorCode) {

    public CourseModule {
        Objects.requireNonNull(id, "module id must not be null");
        Guard.isTrue(position > 0, "module position must be positive");
        Guard.hasText(name, "module name must not be blank");
        name = name.trim();
        Guard.isTrue(name.length() <= Course.NAME_MAX_LENGTH, "module name must be at most " + Course.NAME_MAX_LENGTH + " characters");
        Guard.isTrue(cfu > 0, "module cfu must be positive");
    }

    public static CourseModule create(int position, String name, int cfu, ProfessorCode professorCode) {
        return new CourseModule(CourseModuleId.newId(), position, name, cfu, professorCode);
    }

    /** The same module taught by another professor, or by nobody (null). */
    CourseModule taughtBy(ProfessorCode newProfessor) {
        return new CourseModule(id, position, name, cfu, newProfessor);
    }

    public boolean isTaughtBy(ProfessorCode professor) {
        return professorCode != null && professorCode.equals(professor);
    }
}
