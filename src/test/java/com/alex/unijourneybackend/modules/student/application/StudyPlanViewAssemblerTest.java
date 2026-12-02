package com.alex.unijourneybackend.modules.student.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.enums.CourseType;
import com.alex.unijourneybackend.modules.student.application.readmodel.StudyPlanAction;
import com.alex.unijourneybackend.modules.student.application.readmodel.StudyPlanCourseView;
import com.alex.unijourneybackend.modules.student.application.readmodel.StudyPlanViewAssembler;

class StudyPlanViewAssemblerTest {

    private final StudyPlanViewAssembler assembler =
        new StudyPlanViewAssembler(mock(CourseRepositoryPort.class), mock(DegreeCourseRepositoryPort.class));

    private static Course course(String name, int cfu, int year) {
        Course course = mock(Course.class);
        when(course.getName()).thenReturn(name);
        when(course.getCfu()).thenReturn(cfu);
        when(course.getYearOfStudy()).thenReturn(year);
        when(course.getType()).thenReturn(CourseType.values()[0]);
        return course;
    }

    @Test
    void onlyCandidatesWithTheSameCfuCanBeSwappedIn() {
        List<StudyPlanCourseView> candidates = assembler.candidates(
            List.of(course("B", 6, 2), course("A", 9, 1)), "INGEGNERIA", 6);

        assertThat(candidates).extracting(view -> view.name()).containsExactly("A", "B"); // NOSONAR java:S1612
        assertThat(candidates.get(0).allows(StudyPlanAction.SWAP_IN)).isFalse();
        assertThat(candidates.get(1).allows(StudyPlanAction.SWAP_IN)).isTrue();
    }

    @Test
    void browsingWithoutACourseToReplaceOffersNoSwap() {
        assertThat(assembler.candidates(List.of(course("A", 6, 1)), "INGEGNERIA", null))
            .allSatisfy(c -> assertThat(c.actions()).isEmpty());
    }
}
