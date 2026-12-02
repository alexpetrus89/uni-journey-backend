package com.alex.unijourneybackend.modules.degree_course.infrastructure.persistence;

import com.alex.unijourneybackend.common.infrastructure.persistence.VersionedJpaEntity;
import com.alex.unijourneybackend.modules.degree_course.domain.model.DegreeCourse;
import com.alex.unijourneybackend.modules.degree_course.infrastructure.persistence.embeddable.DegreeCourseIdEmbeddable;
import com.alex.unijourneybackend.modules.degree_course.domain.enums.DegreeType;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(
    name = "DEGREE_COURSES",
    schema = "academic",
    uniqueConstraints = @UniqueConstraint(name = "uq_degree_name", columnNames = "name")
)
public class DegreeCourseJpaEntity extends VersionedJpaEntity {

    @EmbeddedId
    private DegreeCourseIdEmbeddable id;

    @Column(name = "name", nullable = false, length = DegreeCourse.NAME_MAX_LENGTH)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "graduation_class", nullable = false)
    private DegreeType graduationClass;

    @Column(name = "duration")
    private int duration;

    protected DegreeCourseJpaEntity() { }

    public DegreeCourseIdEmbeddable getId() { return id; }
    public void setId(DegreeCourseIdEmbeddable id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public DegreeType getGraduationClass() { return graduationClass; }
    public void setGraduationClass(DegreeType graduationClass) { this.graduationClass = graduationClass; }
    public int getDuration() { return duration; }
    public void setDuration(int duration) { this.duration = duration; }


}