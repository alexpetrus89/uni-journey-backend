package com.alex.unijourneybackend.modules.student.infrastructure.persistence;

import java.time.LocalDate;
import java.util.UUID;

import org.hibernate.annotations.SQLRestriction;

import com.alex.unijourneybackend.modules.student.domain.enums.CareerStatus;
import com.alex.unijourneybackend.modules.student.infrastructure.persistence.embeddable.RegisterEmbeddable;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

/**
 * Student career (V20): one row per enrollment of an account in a degree course. The primary key
 * is the career id (the account id for the careers that existed before V20); {@code account_id}
 * references the account (auth.users, owned by the user module) by id only, never through its
 * JPA entity. {@code is_current} marks the career the account works with.
 */
@Entity
@Table(name = "STUDENTS", schema = "people")
// removed profiles are soft deleted (V12): registers are referenced by the exam history
@SQLRestriction("deleted = false")
public class StudentJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "account_id", nullable = false, updatable = false)
    private UUID accountId;

    @Column(name = "deleted", nullable = false)
    private boolean deleted;

    @Column(name = "is_current", nullable = false)
    private boolean current = true;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private CareerStatus status;

    @Column(name = "enrolled_on", nullable = false, updatable = false)
    private LocalDate enrolledOn;

    /** Year of course the career started from (V34). */
    @Column(name = "entry_year", nullable = false, updatable = false)
    private int entryYear = 1;

    @Column(name = "transferred_on")
    private LocalDate transferredOn;

    @Column(name = "graduated_on")
    private LocalDate graduatedOn;

    @Column(name = "final_grade")
    private Integer finalGrade;

    @Column(name = "final_honors", nullable = false)
    private boolean finalHonors;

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

    protected StudentJpaEntity() {}

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getAccountId() { return accountId; }
    public void setAccountId(UUID accountId) { this.accountId = accountId; }
    public boolean isCurrent() { return current; }
    public void setCurrent(boolean current) { this.current = current; }
    public CareerStatus getStatus() { return status; }
    public void setStatus(CareerStatus status) { this.status = status; }
    public LocalDate getEnrolledOn() { return enrolledOn; }
    public void setEnrolledOn(LocalDate enrolledOn) { this.enrolledOn = enrolledOn; }
    public int getEntryYear() { return entryYear; }
    public void setEntryYear(int entryYear) { this.entryYear = entryYear; }
    public LocalDate getTransferredOn() { return transferredOn; }
    public void setTransferredOn(LocalDate transferredOn) { this.transferredOn = transferredOn; }
    public LocalDate getGraduatedOn() { return graduatedOn; }
    public void setGraduatedOn(LocalDate graduatedOn) { this.graduatedOn = graduatedOn; }
    public Integer getFinalGrade() { return finalGrade; }
    public void setFinalGrade(Integer finalGrade) { this.finalGrade = finalGrade; }
    public boolean isFinalHonors() { return finalHonors; }
    public void setFinalHonors(boolean finalHonors) { this.finalHonors = finalHonors; }
    public boolean isDeleted() { return deleted; }
    public void markDeleted() { this.deleted = true; }
    public RegisterEmbeddable getRegister() { return register; }
    public void setRegister(RegisterEmbeddable register) { this.register = register; }
    public UUID getDegreeCourseId() { return degreeCourseId; }
    public void setDegreeCourseId(UUID degreeCourseId) { this.degreeCourseId = degreeCourseId; }
    public StudyPlanJpaEntity getStudyPlan() { return studyPlan; }
    public void setStudyPlan(StudyPlanJpaEntity studyPlan) { this.studyPlan = studyPlan; }


}
