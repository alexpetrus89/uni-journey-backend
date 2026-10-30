package com.alex.unijourneybackend.modules.professor.infrastructure.persistence;

import com.alex.unijourneybackend.modules.professor.infrastructure.persistence.embeddable.ProfessorCodeEmbeddable;
import com.alex.unijourneybackend.modules.user.infrastructure.persistence.UserJpaEntity;

import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.Table;

@Entity
@Table(name = "PROFESSORS", schema = "people")
@PrimaryKeyJoinColumn(name = "id")
public class ProfessorJpaEntity extends UserJpaEntity {

    @Embedded
    private ProfessorCodeEmbeddable professorCode;

    protected ProfessorJpaEntity() { }

    public ProfessorCodeEmbeddable getProfessorCode() { return professorCode; }
    public void setProfessorCode(ProfessorCodeEmbeddable professorCode) { this.professorCode = professorCode; }
}
