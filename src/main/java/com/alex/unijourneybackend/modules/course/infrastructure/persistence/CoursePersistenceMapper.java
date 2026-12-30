package com.alex.unijourneybackend.modules.course.infrastructure.persistence;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.alex.unijourneybackend.modules.course.domain.model.CourseModule;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseModuleId;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.course.domain.valueobject.MiurCourseCode;
import com.alex.unijourneybackend.modules.course.infrastructure.persistence.embeddable.CourseIdEmbeddable;
import com.alex.unijourneybackend.modules.course.infrastructure.persistence.embeddable.MiurCourseCodeEmbeddable;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;

@Component
public class CoursePersistenceMapper {

    public CourseJpaEntity newEntity() { return new CourseJpaEntity(); }

    public Course toDomain(CourseJpaEntity e) {
        Course course = Course.restore(
            new CourseId(e.getId().id()),
            new MiurCourseCode(e.getCode().value()),
            e.getName(),
            e.getType(),
            e.getCfu(),
            e.isMandatoryCourse(),
            e.getYearOfStudy(),
            e.getProfessorCode() == null ? null : new ProfessorCode(e.getProfessorCode()),
            new DegreeCourseId(e.getDegreeCourseId()),
            e.getModules().stream()
                .map(m -> new CourseModule(
                    new CourseModuleId(m.getId()),
                    m.getPosition(),
                    m.getName(),
                    m.getCfu(),
                    m.getProfessorCode() == null ? null : new ProfessorCode(m.getProfessorCode()),
                    m.getSemester()))
                .toList());
        course.changeSemester(e.getSemester());
        course.changeActivity(e.getActivity());
        return course;
    }

    public void copyInto(Course c, CourseJpaEntity e) {
        // id, codice MIUR e corso di laurea non cambiano dopo la creazione
        if (e.getId() == null) {
            e.setId(new CourseIdEmbeddable(c.getId().id()));
            e.setCode(new MiurCourseCodeEmbeddable(c.getCode().value()));
            e.setDegreeCourseId(c.getDegreeCourseId().id());
        }
        e.setName(c.getName());
        e.setType(c.getType());
        e.setActivity(c.getActivity());
        e.setCfu(c.getCfu());
        e.setYearOfStudy(c.getYearOfStudy());
        e.setSemester(c.getSemester());
        e.setMandatoryCourse(c.isMandatoryCourse());
        e.setProfessorCode(c.getProfessorCode() == null ? null : c.getProfessorCode().value());
        copyModules(c, e);
    }

    /** Keeps the module rows in step with the aggregate: same id = same row. */
    private static void copyModules(Course c, CourseJpaEntity e) {
        Map<UUID, CourseModuleJpaEntity> existing = e.getModules().stream()
            .collect(Collectors.toMap(module -> module.getId(), Function.identity()));
        List<CourseModuleJpaEntity> rows = new ArrayList<>();
        for (CourseModule module : c.getModules()) {
            CourseModuleJpaEntity row = existing.getOrDefault(module.id().id(), new CourseModuleJpaEntity(module.id().id()));
            row.setPosition(module.position());
            row.setName(module.name());
            row.setCfu(module.cfu());
            row.setSemester(module.semester());
            row.setProfessorCode(module.professorCode() == null ? null : module.professorCode().value());
            rows.add(row);
        }
        e.getModules().clear();
        e.getModules().addAll(rows);
    }


}