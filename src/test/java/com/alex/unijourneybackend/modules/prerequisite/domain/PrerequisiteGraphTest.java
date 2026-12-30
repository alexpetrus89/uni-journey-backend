package com.alex.unijourneybackend.modules.prerequisite.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.modules.course.domain.enums.CourseType;
import com.alex.unijourneybackend.modules.course.domain.enums.MiurAcronymType;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.model.CourseModule;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseModuleId;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.prerequisite.domain.exception.PrerequisiteNotAllowedException;
import com.alex.unijourneybackend.modules.prerequisite.domain.model.PrerequisiteGraph;

class PrerequisiteGraphTest {

    private static final DegreeCourseId DEGREE = DegreeCourseId.newId();

    private final Course analysis = course("analisi", 1, 1);
    private final Course physics = course("fisica", 1, 1);
    private final Course optimization = course("ottimizzazione", 1, 1);
    private final Course plants = course("impianti", 3, 2);

    @Test
    void aPrerequisiteIsAddedOnce() {
        PrerequisiteGraph graph = graph(Map.of());

        assertThat(graph.add(plants.getId(), analysis.getId())).isTrue();
        assertThat(graph.add(plants.getId(), analysis.getId())).isFalse();
        assertThat(graph.prerequisitesOf(plants.getId())).containsExactly(analysis);
        assertThat(graph.candidatesFor(plants.getId())).containsExactly(physics, optimization);
    }

    @Test
    void aCycleIsRefusedHoweverLong() {
        PrerequisiteGraph graph = graph(Map.of(
            physics.getId(), Set.of(analysis.getId()),
            optimization.getId(), Set.of(physics.getId())));

        assertRefused(graph, analysis, analysis);
        assertRefused(graph, analysis, physics);
        assertRefused(graph, analysis, optimization);
        assertThat(graph.candidatesFor(analysis.getId())).isEmpty();
        // the same end reached by two paths is not a cycle
        assertThat(graph.add(optimization.getId(), analysis.getId())).isTrue();
    }

    @Test
    void aCourseTaughtLaterIsRefused() {
        assertRefused(graph(Map.of()), analysis, plants);
    }

    /** It is passed as a whole, so it counts when its last module ends. */
    @Test
    void anIntegratedCourseLastsUntilItsLastModule() {
        Course integrated = course("integrato", 1, 1);
        integrated.defineModules(List.of(module(1, null), module(2, 2)));
        PrerequisiteGraph graph = new PrerequisiteGraph(List.of(analysis, integrated), Map.of());

        assertRefused(graph, analysis, integrated);
        assertThat(graph.add(integrated.getId(), analysis.getId())).isTrue();
    }

    @Test
    void aCourseOfAnotherDegreeCourseIsNotFound() {
        PrerequisiteGraph graph = graph(Map.of());
        CourseId stranger = CourseId.newId();

        assertThatThrownBy(() -> graph.add(analysis.getId(), stranger)).isInstanceOf(NoSuchElementException.class);
    }

    private static void assertRefused(PrerequisiteGraph graph, Course course, Course prerequisite) {
        assertThatThrownBy(() -> graph.add(course.getId(), prerequisite.getId())).isInstanceOf(PrerequisiteNotAllowedException.class);
    }

    private PrerequisiteGraph graph(Map<CourseId, Set<CourseId>> edges) {
        return new PrerequisiteGraph(List.of(analysis, physics, optimization, plants), edges);
    }

    private static CourseModule module(int position, Integer semester) {
        return new CourseModule(CourseModuleId.newId(), position, "modulo " + position, 6, null, semester);
    }

    private static Course course(String name, int year, int semester) {
        Course course = new Course(MiurAcronymType.values()[0], name, CourseType.MATEMATICA, 12, true, year, null, DEGREE);
        course.changeSemester(semester);
        return course;
    }
}
