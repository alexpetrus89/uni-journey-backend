package com.alex.unijourneybackend.modules.examination.infrastructure.persistence;

import java.time.LocalDate;
import java.util.UUID;

import com.alex.unijourneybackend.common.infrastructure.persistence.VersionedJpaEntity;
import com.alex.unijourneybackend.modules.examination.domain.model.Examination;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "MODULE_RESULTS", schema = "academic")
public class ModuleResultJpaEntity extends VersionedJpaEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "register", nullable = false, length = 20)
    private String register;

    @Column(name = "course_id", nullable = false)
    private UUID courseId;

    @Column(name = "module_id", nullable = false)
    private UUID moduleId;

    @Column(name = "module_name_snapshot", nullable = false, length = Examination.COURSE_NAME_SNAPSHOT_MAX_LENGTH)
    private String moduleNameSnapshot;

    @Column(name = "cfu", nullable = false)
    private Integer cfu;

    @Column(name = "grade", nullable = false)
    private Integer grade;

    @Column(name = "with_honors", nullable = false)
    private boolean withHonors;

    @Column(name = "result_date", nullable = false)
    private LocalDate date;

    @Column(name = "academic_year", nullable = false)
    private Integer academicYear;

    /** Null in the rows written before V42: the academic year above. */
    @Column(name = "valid_through")
    private Integer validThrough;

    @Column(name = "examination_id")
    private UUID examinationId;

    protected ModuleResultJpaEntity() { }

    public ModuleResultJpaEntity(UUID id) { this.id = id; }

    public UUID getId() { return id; }
    public String getRegister() { return register; }
    public void setRegister(String register) { this.register = register; }
    public UUID getCourseId() { return courseId; }
    public void setCourseId(UUID courseId) { this.courseId = courseId; }
    public UUID getModuleId() { return moduleId; }
    public void setModuleId(UUID moduleId) { this.moduleId = moduleId; }
    public String getModuleNameSnapshot() { return moduleNameSnapshot; }
    public void setModuleNameSnapshot(String moduleNameSnapshot) { this.moduleNameSnapshot = moduleNameSnapshot; }
    public Integer getCfu() { return cfu; }
    public void setCfu(Integer cfu) { this.cfu = cfu; }
    public Integer getGrade() { return grade; }
    public void setGrade(Integer grade) { this.grade = grade; }
    public boolean isWithHonors() { return withHonors; }
    public void setWithHonors(boolean withHonors) { this.withHonors = withHonors; }
    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }
    public Integer getAcademicYear() { return academicYear; }
    public void setAcademicYear(Integer academicYear) { this.academicYear = academicYear; }
    public Integer getValidThrough() { return validThrough; }
    public void setValidThrough(Integer validThrough) { this.validThrough = validThrough; }
    public UUID getExaminationId() { return examinationId; }
    public void setExaminationId(UUID examinationId) { this.examinationId = examinationId; }
}
