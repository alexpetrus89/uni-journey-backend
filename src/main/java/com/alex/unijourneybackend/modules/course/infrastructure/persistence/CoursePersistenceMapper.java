package com.alex.unijourneybackend.modules.course.infrastructure.persistence;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.course.domain.valueobject.MiurCourseCode;
import com.alex.unijourneybackend.modules.course.infrastructure.persistence.embeddable.CourseIdEmbeddable;
import com.alex.unijourneybackend.modules.course.infrastructure.persistence.embeddable.MiurCourseCodeEmbeddable;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.degree_course.infrastructure.persistence.embeddable.DegreeCourseIdEmbeddable;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.professor.infrastructure.persistence.embeddable.ProfessorCodeEmbeddable;

@Component
public class CoursePersistenceMapper {

    public CourseJpaEntity newEntity() { return new CourseJpaEntity(); }

    public Course toDomain(CourseJpaEntity e) {
        return Course.restore(
            new CourseId(e.getId().id()),
            new MiurCourseCode(e.getCode().value()),
            e.getName(),
            e.getType(),
            e.getCfu(),
            e.isMandatoryCourse(),
            e.getYearOfStudy(),
            e.getProfessorCode() == null ? null : new ProfessorCode(e.getProfessorCode().value()),
            new DegreeCourseId(e.getDegreeCourseId().id()));
    }

    public void copyInto(Course c, CourseJpaEntity e) {
        // id, codice MIUR e corso di laurea non cambiano dopo la creazione
        if (e.getId() == null) {
            e.setId(new CourseIdEmbeddable(c.getId().id()));
            e.setCode(new MiurCourseCodeEmbeddable(c.getCode().value()));
            e.setDegreeCourseId(new DegreeCourseIdEmbeddable(c.getDegreeCourseId().id()));
        }
        e.setName(c.getName());
        e.setType(c.getType());
        e.setCfu(c.getCfu());
        e.setYearOfStudy(c.getYearOfStudy());
        e.setMandatoryCourse(c.isMandatoryCourse());
        e.setProfessorCode(c.getProfessorCode() == null ? null : new ProfessorCodeEmbeddable(c.getProfessorCode().value()));
    }


}