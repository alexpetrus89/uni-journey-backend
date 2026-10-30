package com.alex.unijourneybackend.modules.professor.infrastructure.persistence;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.professor.domain.model.Professor;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.professor.infrastructure.persistence.embeddable.ProfessorCodeEmbeddable;
import com.alex.unijourneybackend.modules.user.infrastructure.persistence.UserMapper;
import com.alex.unijourneybackend.modules.user.infrastructure.persistence.UserTypeMapper;

@Component
public class ProfessorTypeMapper implements UserTypeMapper<ProfessorJpaEntity, Professor> {

    private final UserMapper userMapper;

    public ProfessorTypeMapper(UserMapper userMapper) { this.userMapper = userMapper; }

    @Override public Class<ProfessorJpaEntity> entityType() { return ProfessorJpaEntity.class; }
    @Override public Class<Professor> domainType() { return Professor.class; }
    @Override public ProfessorJpaEntity newEntity() { return new ProfessorJpaEntity(); }

    @Override
    public Professor toDomain(ProfessorJpaEntity entity) {
        return Professor.restore(
            userMapper.toSnapshot(entity),
            new ProfessorCode(entity.getProfessorCode().value()));
    }

    @Override
    public void copyInto(Professor professor, ProfessorJpaEntity entity) {
        userMapper.copyInto(professor.snapshot(), entity);
        entity.setProfessorCode(new ProfessorCodeEmbeddable(professor.getProfessorCode().value()));
    }


}