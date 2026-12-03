package com.alex.unijourneybackend.modules.student.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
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
}
