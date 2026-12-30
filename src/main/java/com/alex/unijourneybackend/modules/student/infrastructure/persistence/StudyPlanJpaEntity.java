package com.alex.unijourneybackend.modules.student.infrastructure.persistence;


import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.alex.unijourneybackend.common.infrastructure.persistence.VersionedJpaEntity;
import com.alex.unijourneybackend.modules.student.domain.model.StudyPlan;
import com.alex.unijourneybackend.modules.student.infrastructure.persistence.embeddable.StudyPlanIdEmbeddable;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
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
    @Column(name = "course_id")
    private final Set<UUID> courseIds = new HashSet<>();

    /** Year of the courses swapped into another course's slot (V10). */
    @ElementCollection
    @CollectionTable(
        name = "STUDY_PLAN_PLACEMENTS",
        schema = "study",
        joinColumns = @JoinColumn(name = "study_plan_id")
    )
    @MapKeyColumn(name = "course_id")
    @Column(name = "year_of_study", nullable = false)
    private final Map<UUID, Integer> placements = new HashMap<>();

    /** Name of the curriculum the plan was copied from (V32), null without one. */
    @Column(name = "curriculum", length = 100)
    private String curriculum;

    @OneToMany(mappedBy = "studyPlan", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position")
    private final List<StudyPlanSlotJpaEntity> slots = new ArrayList<>();

    protected StudyPlanJpaEntity() {}

    public StudyPlanIdEmbeddable getId() { return id; }
    public void setId(StudyPlanIdEmbeddable id) { this.id = id; }
    public String getOrdering() { return ordering; }
    public void setOrdering(String ordering) { this.ordering = ordering; }
    public Set<UUID> getCourseIds() { return courseIds; }   // set vivo: lo sincronizza il mapper
    public Map<UUID, Integer> getPlacements() { return placements; }

    public String getCurriculum() { return curriculum; }
    public void setCurriculum(String curriculum) { this.curriculum = curriculum; }

    public List<StudyPlanSlotJpaEntity> getSlots() { return slots; }


}

