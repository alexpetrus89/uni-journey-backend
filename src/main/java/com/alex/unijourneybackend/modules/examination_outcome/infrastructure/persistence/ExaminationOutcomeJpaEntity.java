package com.alex.unijourneybackend.modules.examination_outcome.infrastructure.persistence;

import com.alex.unijourneybackend.common.infrastructure.persistence.VersionedJpaEntity;
import com.alex.unijourneybackend.modules.examination_outcome.domain.model.ExaminationOutcome;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "EXAMINATION_OUTCOMES", schema = "academic")
public class ExaminationOutcomeJpaEntity extends VersionedJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "outcome_id")
    private Long id;

    @Column(name = "examination_appeal_id", nullable = false)
    private Long appealId;

    @Column(name = "register", nullable = false, length = Register.LENGTH)
    private String register;

    @Column(name = "present", nullable = false)
    private boolean present;

    @Column(name = "grade", nullable = false)
    private int grade;

    @Column(name = "with_honors", nullable = false)
    private boolean withHonors;

    @Column(name = "accepted", nullable = false)     // nel dominio: "resolved"
    private boolean accepted;

    @Column(name = "graded", nullable = false)
    private boolean graded;

    @Column(name = "message", length = ExaminationOutcome.MESSAGE_MAX_LENGTH)
    private String message;

    protected ExaminationOutcomeJpaEntity() { }

    public Long getId() { return id; }
    public Long getAppealId() { return appealId; }
    public void setAppealId(Long appealId) { this.appealId = appealId; }
    public String getRegister() { return register; }
    public void setRegister(String register) { this.register = register; }
    public boolean isPresent() { return present; }
    public void setPresent(boolean present) { this.present = present; }
    public int getGrade() { return grade; }
    public void setGrade(int grade) { this.grade = grade; }
    public boolean isWithHonors() { return withHonors; }
    public void setWithHonors(boolean withHonors) { this.withHonors = withHonors; }
    public boolean isAccepted() { return accepted; }
    public void setAccepted(boolean accepted) { this.accepted = accepted; }
    public boolean isGraded() { return graded; }
    public void setGraded(boolean graded) { this.graded = graded; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }


}