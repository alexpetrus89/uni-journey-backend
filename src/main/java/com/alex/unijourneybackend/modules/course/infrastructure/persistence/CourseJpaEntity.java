package com.alex.unijourneybackend.modules.course.infrastructure.persistence;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.hibernate.annotations.BatchSize;

import com.alex.unijourneybackend.common.infrastructure.persistence.VersionedJpaEntity;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.infrastructure.persistence.embeddable.CourseIdEmbeddable;
import com.alex.unijourneybackend.modules.course.infrastructure.persistence.embeddable.MiurCourseCodeEmbeddable;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.course.domain.enums.CourseActivity;
import com.alex.unijourneybackend.modules.course.domain.enums.CourseType;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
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

    @Enumerated(EnumType.STRING)
    @Column(name = "activity", nullable = false)
    private CourseActivity activity;

    @Column(name = "cfu", nullable = false)
    private Integer cfu;

    @Column(name = "year_of_study", nullable = false)
    private Integer yearOfStudy;

    /** Semester of the lectures (V30), null while not known. */
    @Column(name = "semester")
    private Integer semester;

    @Column(name = "mandatory_course", nullable = false)
    private boolean mandatoryCourse;

    // References to other modules are stored by value: no JPA type of theirs leaks in here.
    @Column(name = "professor_code", nullable = true, length = ProfessorCode.LENGTH)
    private String professorCode;

    @Column(name = "degree_course_id", nullable = false)
    private UUID degreeCourseId;

    // the modules of an integrated course, part of the aggregate
    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "course_id", nullable = false, updatable = false)
    @OrderBy("position")
    @BatchSize(size = 50)
    private List<CourseModuleJpaEntity> modules = new ArrayList<>();

    protected CourseJpaEntity() { }

    public CourseIdEmbeddable getId() { return id; }
    public void setId(CourseIdEmbeddable id) { this.id = id; }
    public MiurCourseCodeEmbeddable getCode() { return code; }
    public void setCode(MiurCourseCodeEmbeddable code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public CourseType getType() { return type; }
    public void setType(CourseType type) { this.type = type; }
    public CourseActivity getActivity() { return activity; }
    public void setActivity(CourseActivity activity) { this.activity = activity; }
    public Integer getCfu() { return cfu; }
    public void setCfu(Integer cfu) { this.cfu = cfu; }
    public Integer getYearOfStudy() { return yearOfStudy; }
    public void setYearOfStudy(Integer yearOfStudy) { this.yearOfStudy = yearOfStudy; }
    public Integer getSemester() { return semester; }
    public void setSemester(Integer semester) { this.semester = semester; }

    public boolean isMandatoryCourse() { return mandatoryCourse; }
    public void setMandatoryCourse(boolean mandatoryCourse) { this.mandatoryCourse = mandatoryCourse; }
    public String getProfessorCode() { return professorCode; }
    public void setProfessorCode(String professorCode) { this.professorCode = professorCode; }
    public UUID getDegreeCourseId() { return degreeCourseId; }
    public void setDegreeCourseId(UUID degreeCourseId) { this.degreeCourseId = degreeCourseId; }
    public List<CourseModuleJpaEntity> getModules() { return modules; }


}