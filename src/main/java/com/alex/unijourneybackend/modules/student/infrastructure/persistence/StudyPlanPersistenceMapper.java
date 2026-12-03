package com.alex.unijourneybackend.modules.student.infrastructure.persistence;

import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.student.domain.model.StudyPlan;
import com.alex.unijourneybackend.modules.student.domain.valueobject.StudyPlanId;
import com.alex.unijourneybackend.modules.student.infrastructure.persistence.embeddable.StudyPlanIdEmbeddable;

@Component
public class StudyPlanPersistenceMapper {

    public StudyPlanJpaEntity newEntity() { return new StudyPlanJpaEntity(); }

    public StudyPlan toDomain(StudyPlanJpaEntity e) {
        return StudyPlan.restore(
            new StudyPlanId(e.getId().id()),
            e.getOrdering(),
            e.getCourseIds().stream().map(CourseId::new).collect(Collectors.toSet()));
    }

    public void copyInto(StudyPlan plan, StudyPlanJpaEntity e) {
        if (e.getId() == null) e.setId(new StudyPlanIdEmbeddable(plan.getId().id()));
        e.setOrdering(plan.getOrdering());

        // diff in place: nessuna cancellazione/reinserimento inutile
        Set<UUID> wanted = plan
            .getCourseIds()
            .stream()
            .map(CourseId::id)
            .collect(Collectors.toSet());
        e.getCourseIds().retainAll(wanted);
        e.getCourseIds().addAll(wanted);
    }


}