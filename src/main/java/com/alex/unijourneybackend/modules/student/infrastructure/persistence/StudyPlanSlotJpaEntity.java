package com.alex.unijourneybackend.modules.student.infrastructure.persistence;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Elective slot of a study plan (V32). Only the chosen course ever changes. */
@Entity
@Table(name = "STUDY_PLAN_SLOTS", schema = "study")
public class StudyPlanSlotJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "study_plan_id", nullable = false, updatable = false)
    private StudyPlanJpaEntity studyPlan;

    @Column(name = "position", nullable = false, updatable = false)
    private int position;

    @Column(name = "year_of_study", nullable = false, updatable = false)
    private int yearOfStudy;

    @Column(name = "semester", nullable = false, updatable = false)
    private int semester;

    @Column(name = "cfu", nullable = false, updatable = false)
    private int cfu;

    @Column(name = "course_id")
    private UUID courseId;

    @ElementCollection
    @CollectionTable(name = "STUDY_PLAN_SLOT_OPTIONS", schema = "study", joinColumns = @JoinColumn(name = "slot_id"))
    @Column(name = "course_id")
    private final Set<UUID> options = new HashSet<>();

    protected StudyPlanSlotJpaEntity() {}

    StudyPlanSlotJpaEntity(UUID id, StudyPlanJpaEntity studyPlan, int position, int yearOfStudy, int semester, int cfu, Set<UUID> options) {
        this.id = id;
        this.studyPlan = studyPlan;
        this.position = position;
        this.yearOfStudy = yearOfStudy;
        this.semester = semester;
        this.cfu = cfu;
        this.options.addAll(options);
    }

    public UUID getId() { return id; }
    public int getYearOfStudy() { return yearOfStudy; }
    public int getSemester() { return semester; }
    public int getCfu() { return cfu; }
    public Set<UUID> getOptions() { return options; }
    public UUID getCourseId() { return courseId; }
    public void setCourseId(UUID courseId) { this.courseId = courseId; }
}
