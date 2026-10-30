package com.alex.unijourneybackend.modules.study_plan.infrastructure.persistence;


import java.util.HashSet;
import java.util.Set;

import com.alex.unijourneybackend.common.infrastructure.persistence.VersionedJpaEntity;
import com.alex.unijourneybackend.modules.course.infrastructure.persistence.embeddable.CourseIdEmbeddable;
import com.alex.unijourneybackend.modules.study_plan.domain.model.StudyPlan;
import com.alex.unijourneybackend.modules.study_plan.infrastructure.persistence.embeddable.StudyPlanIdEmbeddable;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;


@Entity
@Table(name = "STUDY_PLANS", schema = "study")
public class StudyPlanJpaEntity extends VersionedJpaEntity {

    @EmbeddedId
    @AttributeOverride(name = "id", column = @Column(name = "study_plan_id"))
    private StudyPlanIdEmbeddable id;

    @Column(name = "ordering", length = StudyPlan.ORDERING_MAX_LENGTH)
    private String ordering;

    @ElementCollection
    @CollectionTable(
        name = "STUDY_PLAN_COURSES",
        schema = "study",
        joinColumns = @JoinColumn(name = "study_plan_id")
    )
    @AttributeOverride(name = "id", column = @Column(name = "course_id"))
    private final Set<CourseIdEmbeddable> courseIds = new HashSet<>();

    protected StudyPlanJpaEntity() { }

    public StudyPlanIdEmbeddable getId() { return id; }
    public void setId(StudyPlanIdEmbeddable id) { this.id = id; }
    public String getOrdering() { return ordering; }
    public void setOrdering(String ordering) { this.ordering = ordering; }
    public Set<CourseIdEmbeddable> getCourseIds() { return courseIds; }   // set vivo: lo sincronizza il mapper


}

