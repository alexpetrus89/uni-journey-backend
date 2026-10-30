package com.alex.unijourneybackend.modules.student.infrastructure.persistence;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.degree_course.infrastructure.persistence.embeddable.DegreeCourseIdEmbeddable;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.student.infrastructure.persistence.embeddable.RegisterEmbeddable;
import com.alex.unijourneybackend.modules.study_plan.infrastructure.persistence.StudyPlanJpaEntity;
import com.alex.unijourneybackend.modules.study_plan.infrastructure.persistence.StudyPlanPersistenceMapper;
import com.alex.unijourneybackend.modules.user.infrastructure.persistence.UserMapper;
import com.alex.unijourneybackend.modules.user.infrastructure.persistence.UserTypeMapper;

@Component
public class StudentTypeMapper implements UserTypeMapper<StudentJpaEntity, Student> {

    private final UserMapper userMapper;
    private final StudyPlanPersistenceMapper studyPlanMapper;

    public StudentTypeMapper(UserMapper userMapper, StudyPlanPersistenceMapper studyPlanMapper) {
        this.userMapper = userMapper;
        this.studyPlanMapper = studyPlanMapper;
    }

    @Override public Class<StudentJpaEntity> entityType() { return StudentJpaEntity.class; }
    @Override public Class<Student> domainType() { return Student.class; }
    @Override public StudentJpaEntity newEntity() { return new StudentJpaEntity(); }

    @Override
    public Student toDomain(StudentJpaEntity entity) {
        return Student.restore(
            userMapper.toSnapshot(entity),
            new Register(entity.getRegister().value()),
            new DegreeCourseId(entity.getDegreeCourseId().id()),
            studyPlanMapper.toDomain(entity.getStudyPlan()));
    }

    @Override
    public void copyInto(Student student, StudentJpaEntity entity) {
        userMapper.copyInto(student.snapshot(), entity);
        entity.setRegister(new RegisterEmbeddable(student.getRegister().value()));
        entity.setDegreeCourseId(new DegreeCourseIdEmbeddable(student.getDegreeCourseId().id()));

        StudyPlanJpaEntity plan = entity.getStudyPlan();
        if (plan == null) {
            plan = studyPlanMapper.newEntity();
            entity.setStudyPlan(plan);       // il cascade ALL lo persiste insieme allo studente
        }
        studyPlanMapper.copyInto(student.getStudyPlan(), plan);
    }


}

