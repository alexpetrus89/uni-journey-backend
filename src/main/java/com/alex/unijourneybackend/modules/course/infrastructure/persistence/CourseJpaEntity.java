package com.alex.unijourneybackend.modules.course.infrastructure.persistence;

import com.alex.unijourneybackend.common.infrastructure.persistence.VersionedJpaEntity;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.infrastructure.persistence.embeddable.CourseIdEmbeddable;
import com.alex.unijourneybackend.modules.course.infrastructure.persistence.embeddable.MiurCourseCodeEmbeddable;
import com.alex.unijourneybackend.modules.degree_course.infrastructure.persistence.embeddable.DegreeCourseIdEmbeddable;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.professor.infrastructure.persistence.embeddable.ProfessorCodeEmbeddable;
import com.alex.unijourneybackend.modules.course.domain.enums.CourseType;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

@Entity
@Table(name = "COURSES", schema = "academic")
public class CourseJpaEntity extends VersionedJpaEntity {

    @EmbeddedId
    private CourseIdEmbeddable id;

    @Embedded
    private MiurCourseCodeEmbeddable code;

    @Column(name = "name", nullable = false, length = Course.NAME_MAX_LENGTH)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false)
    private CourseType type;

    @Column(name = "cfu", nullable = false)
    private Integer cfu;

    @Column(name = "year_of_study", nullable = false)
    private Integer yearOfStudy;

    @Column(name = "mandatory_course", nullable = false)
    private boolean mandatoryCourse;

    // il gemello ha unique=true per i docenti: qui un docente può avere più corsi, quindi si ridefinisce la colonna
    @Embedded
    @AttributeOverride(
        name = "value",
        column = @Column(name = "professor_code", nullable = true, length = ProfessorCode.LENGTH)
    )
    private ProfessorCodeEmbeddable professorCode;

    @Embedded
    @AttributeOverride(name = "id", column = @Column(name = "degree_course_id", nullable = false))
    private DegreeCourseIdEmbeddable degreeCourseId;

    protected CourseJpaEntity() { }

    public CourseIdEmbeddable getId() { return id; }
    public void setId(CourseIdEmbeddable id) { this.id = id; }
    public MiurCourseCodeEmbeddable getCode() { return code; }
    public void setCode(MiurCourseCodeEmbeddable code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public CourseType getType() { return type; }
    public void setType(CourseType type) { this.type = type; }
    public Integer getCfu() { return cfu; }
    public void setCfu(Integer cfu) { this.cfu = cfu; }
    public Integer getYearOfStudy() { return yearOfStudy; }
    public void setYearOfStudy(Integer yearOfStudy) { this.yearOfStudy = yearOfStudy; }
    public boolean isMandatoryCourse() { return mandatoryCourse; }
    public void setMandatoryCourse(boolean mandatoryCourse) { this.mandatoryCourse = mandatoryCourse; }
    public ProfessorCodeEmbeddable getProfessorCode() { return professorCode; }
    public void setProfessorCode(ProfessorCodeEmbeddable professorCode) { this.professorCode = professorCode; }
    public DegreeCourseIdEmbeddable getDegreeCourseId() { return degreeCourseId; }
    public void setDegreeCourseId(DegreeCourseIdEmbeddable degreeCourseId) { this.degreeCourseId = degreeCourseId; }


}