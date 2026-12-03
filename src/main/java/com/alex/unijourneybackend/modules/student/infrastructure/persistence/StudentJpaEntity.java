package com.alex.unijourneybackend.modules.student.infrastructure.persistence;

import java.util.UUID;

import org.hibernate.annotations.SQLRestriction;

import com.alex.unijourneybackend.modules.student.infrastructure.persistence.embeddable.RegisterEmbeddable;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

/**
 * Student profile. The primary key is the account id (FK to auth.users, owned by the user module):
 * the account is referenced by id only, never through its JPA entity.
 */
@Entity
@Table(name = "STUDENTS", schema = "people")
// removed profiles are soft deleted (V12): registers are referenced by the exam history
@SQLRestriction("deleted = false")
public class StudentJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "deleted", nullable = false)
    private boolean deleted;

    @Embedded
    private RegisterEmbeddable register;

    @Column(name = "degree_course_id")
    private UUID degreeCourseId;

    @OneToOne(
        cascade = CascadeType.ALL,
        orphanRemoval = true,
        fetch = FetchType.LAZY,
        optional = false
    )
    @JoinColumn(
        name = "study_plan_id",
        nullable = false,
        unique = true,
        foreignKey = @ForeignKey(name = "fk_student_study_plan")
    )
    private StudyPlanJpaEntity studyPlan;

    protected StudentJpaEntity() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public boolean isDeleted() { return deleted; }
    public void markDeleted() { this.deleted = true; }
    public RegisterEmbeddable getRegister() { return register; }
    public void setRegister(RegisterEmbeddable register) { this.register = register; }
    public UUID getDegreeCourseId() { return degreeCourseId; }
    public void setDegreeCourseId(UUID degreeCourseId) { this.degreeCourseId = degreeCourseId; }
    public StudyPlanJpaEntity getStudyPlan() { return studyPlan; }
    public void setStudyPlan(StudyPlanJpaEntity studyPlan) { this.studyPlan = studyPlan; }


}
