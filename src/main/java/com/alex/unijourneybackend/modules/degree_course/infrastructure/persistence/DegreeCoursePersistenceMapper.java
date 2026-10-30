package com.alex.unijourneybackend.modules.degree_course.infrastructure.persistence;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.degree_course.domain.model.DegreeCourse;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.degree_course.infrastructure.persistence.embeddable.DegreeCourseIdEmbeddable;

@Component
public class DegreeCoursePersistenceMapper {

    public DegreeCourseJpaEntity newEntity() { return new DegreeCourseJpaEntity(); }

    public DegreeCourse toDomain(DegreeCourseJpaEntity e) {
        return DegreeCourse.restore(new DegreeCourseId(e.getId().id()), e.getName(), e.getGraduationClass(), e.getDuration());
    }

    public void copyInto(DegreeCourse d, DegreeCourseJpaEntity e) {
        if (e.getId() == null) e.setId(new DegreeCourseIdEmbeddable(d.getId().id()));   // l'id non cambia mai
        e.setName(d.getName());
        e.setGraduationClass(d.getGraduationClass());
        e.setDuration(d.getDuration());
    }


}