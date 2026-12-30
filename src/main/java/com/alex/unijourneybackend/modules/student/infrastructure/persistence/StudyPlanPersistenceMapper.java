package com.alex.unijourneybackend.modules.student.infrastructure.persistence;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.Objects;
import java.util.function.Function;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.student.domain.model.PlanSlot;
import com.alex.unijourneybackend.modules.student.domain.model.StudyPlan;
import com.alex.unijourneybackend.modules.student.domain.valueobject.StudyPlanId;
import com.alex.unijourneybackend.modules.student.infrastructure.persistence.embeddable.StudyPlanIdEmbeddable;

@Component
public class StudyPlanPersistenceMapper {

    public StudyPlanJpaEntity newEntity() { return new StudyPlanJpaEntity(); }

    public StudyPlan toDomain(StudyPlanJpaEntity e) {
        return StudyPlan.restore(
            new StudyPlanId(
                e.getId().id()),
                e.getOrdering(),
                e.getCourseIds().stream().map(CourseId::new).collect(Collectors.toSet()),
                e.getPlacements().entrySet().stream().collect(Collectors.toMap(p -> new CourseId(p.getKey()), entry -> Objects.requireNonNull(entry).getValue())),
                e.getCurriculum(),
                e.getSlots().stream().map(StudyPlanPersistenceMapper::toDomain).toList()
        );
    }

    public void copyInto(StudyPlan plan, StudyPlanJpaEntity e) {
        if (e.getId() == null) e.setId(new StudyPlanIdEmbeddable(plan.getId().id()));
        e.setOrdering(plan.getOrdering());

        // diff in place: nessuna cancellazione/reinserimento inutile
        Set<UUID> wanted = plan
            .getCourseIds()
            .stream()
            .map(courseId -> Objects.requireNonNull(courseId).id())
            .collect(Collectors.toSet());
        e.getCourseIds().retainAll(wanted);
        e.getCourseIds().addAll(wanted);

        Map<UUID, Integer> placements = plan
            .getPlacements()
            .entrySet()
            .stream()
            .collect(Collectors.toMap(p -> p.getKey().id(), entry -> Objects.requireNonNull(entry).getValue()));
        e.getPlacements().keySet().retainAll(placements.keySet());
        e.getPlacements().putAll(placements);

        e.setCurriculum(plan.getCurriculum().orElse(null));
        copySlots(plan, e);
    }

    private static PlanSlot toDomain(StudyPlanSlotJpaEntity slot) {
        return new PlanSlot(slot.getId(), slot.getYearOfStudy(), slot.getSemester(), slot.getCfu(),
            slot.getOptions().stream().map(CourseId::new).collect(Collectors.toSet()),
            slot.getCourseId() == null ? null : new CourseId(slot.getCourseId()));
    }

    /** Slots are made with the plan and go with it: afterwards only the chosen course changes. */
    private static void copySlots(StudyPlan plan, StudyPlanJpaEntity e) {
        Map<UUID, StudyPlanSlotJpaEntity> stored = e.getSlots().stream()
            .collect(Collectors.toMap(slot -> slot.getId(), Function.identity()));
        e.getSlots().removeIf(slot -> plan.findSlot(slot.getId()).isEmpty());
        int position = 0;
        for (PlanSlot slot : plan.getSlots()) {
            position++;
            StudyPlanSlotJpaEntity entity = stored.get(slot.id());
            if (entity == null) {
                entity = new StudyPlanSlotJpaEntity(slot.id(), e, position, slot.yearOfStudy(), slot.semester(), slot.cfu(),
                    slot.options().stream().map(course -> course.id()).collect(Collectors.toSet()));
                e.getSlots().add(entity);
            }
            entity.setCourseId(slot.chosenCourse().map(course -> course.id()).orElse(null));
        }
    }


}
