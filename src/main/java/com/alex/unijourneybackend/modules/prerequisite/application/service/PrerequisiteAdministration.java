package com.alex.unijourneybackend.modules.prerequisite.application.service;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.prerequisite.application.api.CoursePrerequisites;
import com.alex.unijourneybackend.modules.prerequisite.application.port.out.PrerequisiteRepositoryPort;
import com.alex.unijourneybackend.modules.prerequisite.application.readmodel.CoursePrerequisitesView;
import com.alex.unijourneybackend.modules.prerequisite.application.readmodel.CoursePrerequisitesView.Item;
import com.alex.unijourneybackend.modules.prerequisite.domain.model.PrerequisiteGraph;

/**
 * Reads and changes the prerequisites. A change is valid from the next booking on: the bookings already made and the
 * exams already passed stay. Every change answers with the whole degree course, because it changes
 * what may be added elsewhere too.
 */
@Service
public class PrerequisiteAdministration implements CoursePrerequisites {

    private final PrerequisiteRepositoryPort port;
    private final CourseRepositoryPort courses;
    private final DegreeCourseRepositoryPort degreeCourses;

    public PrerequisiteAdministration(PrerequisiteRepositoryPort port, CourseRepositoryPort courses, DegreeCourseRepositoryPort degreeCourses) {
        this.port = port;
        this.courses = courses;
        this.degreeCourses = degreeCourses;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<CourseId, Set<CourseId>> of(Collection<CourseId> ids) {
        return port.findByCourses(ids);
    }

    @Transactional(readOnly = true)
    public List<CoursePrerequisitesView> ofDegreeCourse(String name) {
        return view(graph(degreeCourses.findByName(name)
            .orElseThrow(() -> new NoSuchElementException("Degree course '%s' not found.".formatted(name)))
            .getId()));
    }

    @Transactional
    public List<CoursePrerequisitesView> add(CourseId courseId, CourseId prerequisite) {
        DegreeCourseId degreeCourse = require(courseId).getDegreeCourseId();
        port.lock(degreeCourse);   // before reading the graph
        PrerequisiteGraph graph = graph(degreeCourse);
        if (graph.add(courseId, prerequisite)) port.add(degreeCourse, courseId, prerequisite);
        return view(graph);
    }

    @Transactional
    public List<CoursePrerequisitesView> remove(CourseId courseId, CourseId prerequisite) {
        DegreeCourseId degreeCourse = require(courseId).getDegreeCourseId();
        port.remove(courseId, prerequisite);   // taking an edge away never makes a cycle: no lock
        return view(graph(degreeCourse));
    }

    private Course require(CourseId id) {
        return courses.findById(id).orElseThrow(() -> new NoSuchElementException("Course with id '%s' not found.".formatted(id)));
    }

    private PrerequisiteGraph graph(DegreeCourseId degreeCourse) {
        return new PrerequisiteGraph(
            courses.findByDegreeCourseId(PageQuery.unpaged(), degreeCourse).content(), port.findByDegreeCourse(degreeCourse));
    }

    private static List<CoursePrerequisitesView> view(PrerequisiteGraph graph) {
        return graph.courses().stream()
            .map(course -> new CoursePrerequisitesView(
                course.getId().toString(), course.getName(), course.getCfu(), course.getYearOfStudy(), course.lastSemester(),
                items(graph.prerequisitesOf(course.getId())), items(graph.candidatesFor(course.getId()))))
            .toList();
    }

    private static List<Item> items(List<Course> courses) {
        return courses.stream()
            .map(course -> new Item(course.getId().toString(), course.getName(), course.getYearOfStudy(), course.lastSemester()))
            .toList();
    }
}
