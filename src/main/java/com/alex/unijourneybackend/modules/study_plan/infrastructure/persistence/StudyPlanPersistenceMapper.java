package com.alex.unijourneybackend.modules.study_plan.infrastructure.persistence;

import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.course.infrastructure.persistence.embeddable.CourseIdEmbeddable;
import com.alex.unijourneybackend.modules.study_plan.domain.model.StudyPlan;
import com.alex.unijourneybackend.modules.study_plan.domain.valueobject.StudyPlanId;
import com.alex.unijourneybackend.modules.study_plan.infrastructure.persistence.embeddable.StudyPlanIdEmbeddable;

@Component
public class StudyPlanPersistenceMapper {

    public StudyPlanJpaEntity newEntity() { return new StudyPlanJpaEntity(); }

    public StudyPlan toDomain(StudyPlanJpaEntity e) {
        return StudyPlan.restore(
            new StudyPlanId(e.getId().id()),
            e.getOrdering(),
            e.getCourseIds().stream().map(c -> new CourseId(c.id())).collect(Collectors.toSet()));
    }

    public void copyInto(StudyPlan plan, StudyPlanJpaEntity e) {
        if (e.getId() == null) e.setId(new StudyPlanIdEmbeddable(plan.getId().id()));
        e.setOrdering(plan.getOrdering());

        // diff in place: nessuna cancellazione/reinserimento inutile
        Set<CourseIdEmbeddable> wanted = plan
            .getCourseIds()
            .stream()
            .map(c -> new CourseIdEmbeddable(c.id()))
            .collect(Collectors.toSet());
        e.getCourseIds().retainAll(wanted);
        e.getCourseIds().addAll(wanted);
    }


}