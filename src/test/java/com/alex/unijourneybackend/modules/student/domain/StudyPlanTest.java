package com.alex.unijourneybackend.modules.student.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.curriculum.domain.model.Curriculum.ElectiveSlot;
import com.alex.unijourneybackend.modules.curriculum.domain.model.Curriculum.PlannedCourse;
import com.alex.unijourneybackend.modules.curriculum.domain.model.Curriculum;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.student.domain.model.StudyPlan;
import com.alex.unijourneybackend.modules.student.domain.valueobject.StudyPlanId;

class StudyPlanTest {

    private final CourseId elective = new CourseId(UUID.randomUUID());
    private final CourseId fromOtherDegree = new CourseId(UUID.randomUUID());
    private final CourseId another = new CourseId(UUID.randomUUID());

    @Test
    void aSwappedInCourseTakesTheYearOfTheReplacedOne() {
        StudyPlan plan = new StudyPlan("ORD270", Set.of(elective));

        plan.replaceCourse(elective, fromOtherDegree, 2);

        assertThat(plan.getCourseIds()).containsExactly(fromOtherDegree);
        assertThat(plan.placementOf(fromOtherDegree)).contains(2);
    }

    @Test
    void replacingASwappedInCourseKeepsTheSlotAndDropsTheOldPlacement() {
        StudyPlan plan = StudyPlan.restore(StudyPlanId.newId(), "ORD270", Set.of(fromOtherDegree), Map.of(fromOtherDegree, 2));

        plan.replaceCourse(fromOtherDegree, another, plan.placementOf(fromOtherDegree).orElseThrow());

        assertThat(plan.getPlacements()).containsOnly(Map.entry(another, 2));
    }

    @Test
    void coursesOfTheOwnDegreeHaveNoPlacement() {
        assertThat(new StudyPlan("ORD270", Set.of(elective)).placementOf(elective)).isEmpty();
    }

    @Test
    void aChosenCourseTakesTheYearOfItsSlotAndCanBeChanged() {
        StudyPlan plan = planWithSlot(Set.of());
        UUID slot = plan.getSlots().get(0).id();
        assertThat(plan.isComplete()).isFalse();
        assertThat(plan.openCfu()).isEqualTo(6);

        assertThat(plan.choose(slot, fromOtherDegree, 6)).isEmpty();
        assertThat(plan.placementOf(fromOtherDegree)).contains(3);
        assertThat(plan.isComplete()).isTrue();
        assertThat(plan.openCfu()).isZero();

        assertThat(plan.choose(slot, another, 6)).contains(fromOtherDegree);
        assertThat(plan.getCourseIds()).containsExactlyInAnyOrder(elective, another);
        assertThat(plan.getSlots().get(0).chosen()).isEqualTo(another);
    }

    @Test
    void aSlotRefusesOtherCfuCoursesOutOfItsGroupAndThoseAlreadyInThePlan() {
        StudyPlan plan = planWithSlot(Set.of(another));
        UUID slot = plan.getSlots().get(0).id();

        assertThatThrownBy(() -> plan.choose(slot, another, 9)).isInstanceOf(StateConflictException.class);
        assertThatThrownBy(() -> plan.choose(slot, fromOtherDegree, 6)).isInstanceOf(StateConflictException.class);
        assertThatThrownBy(() -> plan.choose(slot, elective, 6)).isInstanceOf(StateConflictException.class);
        assertThat(plan.getCourseIds()).containsExactly(elective);
    }

    @Test
    void aCourseThatLeavesThePlanEmptiesItsSlot() {
        StudyPlan plan = planWithSlot(Set.of());
        plan.choose(plan.getSlots().get(0).id(), another, 6);

        plan.removeCourse(another);

        assertThat(plan.getSlots().get(0).isEmpty()).isTrue();
    }

    @Test
    void startingOverTakesCurriculumAndSlotsOfTheNewPlan() {
        StudyPlan plan = new StudyPlan("ORD270", Set.of(another));
        plan.startOver(planWithSlot(Set.of()));

        assertThat(plan.getCurriculum()).contains("Automazione");
        assertThat(plan.getCourseIds()).containsExactly(elective);
        assertThat(plan.getSlots()).hasSize(1);
        plan.startOver(new StudyPlan("ORD509", Set.of(another)));
        assertThat(plan.getCurriculum()).isEmpty();
        assertThat(plan.getSlots()).isEmpty();
    }

    /** {@link #elective} fixed, and one slot of 6 CFU in the third year. */
    private StudyPlan planWithSlot(Set<CourseId> options) {
        return StudyPlan.of("ORD270", new Curriculum(DegreeCourseId.newId(), "Automazione", null,
            List.of(new PlannedCourse(elective, null)), List.of(new ElectiveSlot(3, 1, 6, options))));
    }
}
