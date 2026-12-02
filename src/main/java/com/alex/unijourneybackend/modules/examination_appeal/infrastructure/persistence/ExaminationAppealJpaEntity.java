package com.alex.unijourneybackend.modules.examination_appeal.infrastructure.persistence;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

import com.alex.unijourneybackend.common.infrastructure.persistence.VersionedJpaEntity;
import com.alex.unijourneybackend.modules.course.infrastructure.persistence.embeddable.CourseIdEmbeddable;
import com.alex.unijourneybackend.modules.examination_appeal.domain.model.ExaminationAppeal;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.professor.infrastructure.persistence.embeddable.ProfessorCodeEmbeddable;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

@Entity
@Table(name = "EXAMINATION_APPEALS", schema = "academic")
public class ExaminationAppealJpaEntity extends VersionedJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "examination_appeal_id")
    private Long id;

    @Embedded
    @AttributeOverride(name = "id", column = @Column(name = "course_id", nullable = false))
    private CourseIdEmbeddable courseId;

    @Embedded
    @AttributeOverride(name = "value",
        column = @Column(name = "professor_unique_code", nullable = false, length = ProfessorCode.LENGTH))
    private ProfessorCodeEmbeddable professorCode;

    @Column(name = "description", length = ExaminationAppeal.DESCRIPTION_MAX_LENGTH)
    private String description;

    @Column(name = "date", nullable = false)
    private LocalDate date;

    @ElementCollection
    @CollectionTable(
        name = "EXAMINATION_APPEAL_REGISTERS",
        schema = "academic",
        joinColumns = @JoinColumn(name = "examination_appeal_id")
    )
    @Column(name = "register", nullable = false, length = Register.LENGTH)
    private final Set<String> registers = new HashSet<>();

    protected ExaminationAppealJpaEntity() { }

    public Long getId() { return id; }
    public CourseIdEmbeddable getCourseId() { return courseId; }
    public void setCourseId(CourseIdEmbeddable courseId) { this.courseId = courseId; }
    public ProfessorCodeEmbeddable getProfessorCode() { return professorCode; }
    public void setProfessorCode(ProfessorCodeEmbeddable professorCode) { this.professorCode = professorCode; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }
    public Set<String> getRegisters() { return registers; } // set vivo: lo sincronizza il mapper


}



