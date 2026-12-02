package com.alex.unijourneybackend.modules.examination.infrastructure.persistence;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.course.infrastructure.persistence.embeddable.CourseIdEmbeddable;
import com.alex.unijourneybackend.modules.examination.domain.model.Examination;
import com.alex.unijourneybackend.modules.examination.domain.valueobject.ExaminationId;
import com.alex.unijourneybackend.modules.examination.infrastructure.persistence.embeddable.ExaminationIdEmbeddable;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

@Component
public class ExaminationPersistenceMapper {

    public ExaminationJpaEntity newEntity() { return new ExaminationJpaEntity(); }

    public Examination toDomain(ExaminationJpaEntity e) {
        return Examination.restore(
            new ExaminationId(e.getId().id()),
            new CourseId(e.getCourseId().id()),
            e.getCourseNameSnapshot(),
            new Register(e.getRegister()),
            e.getStudentFirstName(),
            e.getStudentLastName(),
            e.getGrade(),
            e.isWithHonors(),
            e.getDate()
        );
    }

    public void copyInto(Examination x, ExaminationJpaEntity e) {
        if (e.getId() == null) {   // lo snapshot non cambia dopo la creazione
            e.setId(new ExaminationIdEmbeddable(x.getId().id()));
            e.setCourseId(new CourseIdEmbeddable(x.getCourseId().id()));
            e.setCourseNameSnapshot(x.getCourseNameSnapshot());
            e.setRegister(x.getRegister().value());
            e.setStudentFirstName(x.getStudentFirstName());
            e.setStudentLastName(x.getStudentLastName());
            e.setDate(x.getDate());
        }
        e.setGrade(x.getGrade());
        e.setWithHonors(x.isWithHonors());
    }


}