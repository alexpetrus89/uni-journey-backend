package com.alex.unijourneybackend.modules.course.infrastructure.persistence;

import java.util.UUID;

import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A module of an integrated course; saved with its course (no version of its own). */
@Entity
@Table(name = "COURSE_MODULES", schema = "academic")
public class CourseModuleJpaEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "position", nullable = false)
    private Integer position;

    @Column(name = "name", nullable = false, length = Course.NAME_MAX_LENGTH)
    private String name;

    @Column(name = "cfu", nullable = false)
    private Integer cfu;

    @Column(name = "professor_code", length = ProfessorCode.LENGTH)
    private String professorCode;

    /** Semester of the lectures (V30), null when it follows the course's. */
    @Column(name = "semester")
    private Integer semester;

    protected CourseModuleJpaEntity() { }

    public CourseModuleJpaEntity(UUID id) { this.id = id; }

    public UUID getId() { return id; }
    public Integer getPosition() { return position; }
    public void setPosition(Integer position) { this.position = position; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Integer getCfu() { return cfu; }
    public void setCfu(Integer cfu) { this.cfu = cfu; }
    public Integer getSemester() { return semester; }
    public void setSemester(Integer semester) { this.semester = semester; }
    public String getProfessorCode() { return professorCode; }
    public void setProfessorCode(String professorCode) { this.professorCode = professorCode; }
}
