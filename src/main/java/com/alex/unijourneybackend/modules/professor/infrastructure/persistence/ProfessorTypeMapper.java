package com.alex.unijourneybackend.modules.professor.infrastructure.persistence;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.professor.domain.model.Professor;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.professor.infrastructure.persistence.embeddable.ProfessorCodeEmbeddable;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** Professor profile: domain <-> JPA. */
@Component
public class ProfessorTypeMapper {

    public ProfessorJpaEntity newEntity() { return new ProfessorJpaEntity(); }

    public Professor toDomain(ProfessorJpaEntity entity) {
        return Professor.restore(
            new UserId(entity.getId()),
            new ProfessorCode(entity.getProfessorCode().value()));
    }

    public void copyInto(Professor professor, ProfessorJpaEntity entity) {
        if (entity.getId() == null) entity.setId(professor.getId().id());
        entity.setProfessorCode(new ProfessorCodeEmbeddable(professor.getProfessorCode().value()));
    }


}
