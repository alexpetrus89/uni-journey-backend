package com.alex.unijourneybackend.modules.student.infrastructure.persistence;

import com.alex.unijourneybackend.modules.degree_course.infrastructure.persistence.embeddable.DegreeCourseIdEmbeddable;
import com.alex.unijourneybackend.modules.student.infrastructure.persistence.embeddable.RegisterEmbeddable;
import com.alex.unijourneybackend.modules.study_plan.infrastructure.persistence.StudyPlanJpaEntity;
import com.alex.unijourneybackend.modules.user.infrastructure.persistence.UserJpaEntity;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.Table;

@Entity
@Table(name = "STUDENTS", schema = "people")
@PrimaryKeyJoinColumn(name = "id")
public class StudentJpaEntity extends UserJpaEntity {

    @Embedded
    private RegisterEmbeddable register;

    @Embedded
    @AttributeOverride(name = "id", column = @Column(name = "degree_course_id"))
    private DegreeCourseIdEmbeddable degreeCourseId;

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

    public RegisterEmbeddable getRegister() { return register; }
    public void setRegister(RegisterEmbeddable register) { this.register = register; }
    public DegreeCourseIdEmbeddable getDegreeCourseId() { return degreeCourseId; }
    public void setDegreeCourseId(DegreeCourseIdEmbeddable degreeCourseId) { this.degreeCourseId = degreeCourseId; }
    public StudyPlanJpaEntity getStudyPlan() { return studyPlan; }
    public void setStudyPlan(StudyPlanJpaEntity studyPlan) { this.studyPlan = studyPlan; }


}