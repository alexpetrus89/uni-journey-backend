package com.alex.unijourneybackend.modules.student.infrastructure.persistence;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.valueobject.CareerId;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Graduation;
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
        Graduation graduation = entity.getGraduatedOn() == null || entity.getFinalGrade() == null
            ? null
            : new Graduation(entity.getGraduatedOn(), entity.getFinalGrade(), entity.isFinalHonors());
        return Student.restore(
            new CareerId(entity.getId()),
            new UserId(entity.getAccountId()),
            new Register(entity.getRegister().value()),
            new DegreeCourseId(entity.getDegreeCourseId()),
            studyPlanMapper.toDomain(entity.getStudyPlan()),
            entity.getEnrolledOn(),
            entity.getStatus(),
            graduation);
    }

    public void copyInto(Student student, StudentJpaEntity entity) {
        if (entity.getId() == null) {
            entity.setId(student.getCareerId().id());
            entity.setAccountId(student.getId().id());
            entity.setEnrolledOn(student.getEnrolledOn());
        }
        entity.setStatus(student.getStatus());
        entity.setGraduatedOn(student.getGraduation().map(Graduation::date).orElse(null));
        entity.setFinalGrade(student.getGraduation().map(Graduation::finalGrade).orElse(null));
        entity.setFinalHonors(student.getGraduation().map(Graduation::honors).orElse(false));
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
