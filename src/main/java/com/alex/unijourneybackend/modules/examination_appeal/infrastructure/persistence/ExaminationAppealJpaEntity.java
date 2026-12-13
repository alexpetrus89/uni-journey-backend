package com.alex.unijourneybackend.modules.examination_appeal.infrastructure.persistence;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import com.alex.unijourneybackend.common.infrastructure.persistence.VersionedJpaEntity;
import com.alex.unijourneybackend.modules.examination_appeal.domain.model.ExaminationAppeal;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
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

    @Column(name = "course_id", nullable = false)
    private UUID courseId;

    @Column(name = "module_id")
    private UUID moduleId;

    @Column(name = "professor_unique_code", nullable = false, length = ProfessorCode.LENGTH)
    private String professorCode;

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
    public UUID getCourseId() { return courseId; }
    public void setCourseId(UUID courseId) { this.courseId = courseId; }
    public UUID getModuleId() { return moduleId; }
    public void setModuleId(UUID moduleId) { this.moduleId = moduleId; }
    public String getProfessorCode() { return professorCode; }
    public void setProfessorCode(String professorCode) { this.professorCode = professorCode; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }
    public Set<String> getRegisters() { return registers; } // set vivo: lo sincronizza il mapper


}



