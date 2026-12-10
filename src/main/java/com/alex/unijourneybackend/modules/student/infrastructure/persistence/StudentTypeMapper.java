package com.alex.unijourneybackend.modules.student.infrastructure.persistence;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.student.infrastructure.persistence.embeddable.RegisterEmbeddable;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** Student profile: domain <-> JPA. */
@Component
public class StudentTypeMapper {

    private final StudyPlanPersistenceMapper studyPlanMapper;

    public StudentTypeMapper(StudyPlanPersistenceMapper studyPlanMapper) {
        this.studyPlanMapper = studyPlanMapper;
    }

    public StudentJpaEntity newEntity() { return new StudentJpaEntity(); }

    public Student toDomain(StudentJpaEntity entity) {
        return Student.restore(
            new UserId(entity.getId()),
            new Register(entity.getRegister().value()),
            new DegreeCourseId(entity.getDegreeCourseId()),
            studyPlanMapper.toDomain(entity.getStudyPlan())
        );
    }

    public void copyInto(Student student, StudentJpaEntity entity) {
        if (entity.getId() == null) entity.setId(student.getId().id());
        entity.setRegister(new RegisterEmbeddable(student.getRegister().value()));
        entity.setDegreeCourseId(student.getDegreeCourseId().id());

        StudyPlanJpaEntity plan = entity.getStudyPlan();
        if (plan == null) {
            plan = studyPlanMapper.newEntity();
            entity.setStudyPlan(plan);       // il cascade ALL lo persiste insieme allo studente
        }
        studyPlanMapper.copyInto(student.getStudyPlan(), plan);
    }


}
