package com.alex.unijourneybackend.modules.professor.infrastructure.persistence;

import java.util.UUID;

import org.hibernate.annotations.SQLRestriction;

import com.alex.unijourneybackend.modules.professor.infrastructure.persistence.embeddable.ProfessorCodeEmbeddable;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Professor profile; the primary key is the account id (FK to auth.users), referenced by id only. */
@Entity
@Table(name = "PROFESSORS", schema = "people")
// removed profiles are soft deleted (V12): professor codes are referenced by courses and appeals
@SQLRestriction("deleted = false")
public class ProfessorJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "deleted", nullable = false)
    private boolean deleted;

    @Embedded
    private ProfessorCodeEmbeddable professorCode;

    protected ProfessorJpaEntity() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public boolean isDeleted() { return deleted; }
    public void markDeleted() { this.deleted = true; }
    public ProfessorCodeEmbeddable getProfessorCode() { return professorCode; }
    public void setProfessorCode(ProfessorCodeEmbeddable professorCode) { this.professorCode = professorCode; }
}
