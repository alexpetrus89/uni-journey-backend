package com.alex.unijourneybackend.modules.prerequisite.infrastructure.persistence;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.infrastructure.persistence.DataAccessGuard;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.prerequisite.application.port.out.PrerequisiteRepositoryPort;

/** Plain SQL: the edges of a graph are pairs of ids, without a life of their own to map. */
@Repository
@Transactional(readOnly = true)
public class JdbcPrerequisiteRepository implements PrerequisiteRepositoryPort {

    private static final String FIND_ERROR = "Database error while fetching the prerequisites.";
    private static final String SAVE_ERROR = "Database error while changing the prerequisites.";
    private static final String DEGREE_COURSE = "degreeCourse";
    private static final String COURSE = "course";
    private static final String PREREQUISITE = "prerequisite";
    private static final String SELECT = "SELECT course_id, prerequisite_id FROM academic.course_prerequisites WHERE ";

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcPrerequisiteRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Map<CourseId, Set<CourseId>> findByCourses(Collection<CourseId> courses) {
        if (courses.isEmpty()) return Map.of();
        return find(SELECT + "course_id IN (:courses)", Map.of("courses", courses.stream().map(CourseId::id).toList()));
    }

    @Override
    public Map<CourseId, Set<CourseId>> findByDegreeCourse(DegreeCourseId degreeCourse) {
        return find(SELECT + "degree_course_id = :degreeCourse", Map.of(DEGREE_COURSE, degreeCourse.id()));
    }

    @Override
    @Transactional
    public void lock(DegreeCourseId degreeCourse) {
        // NO KEY: rows that refer to the degree course (a new career) do not wait
        DataAccessGuard.run(SAVE_ERROR, () -> jdbc.queryForList(
            "SELECT id FROM academic.degree_courses WHERE id = :degreeCourse FOR NO KEY UPDATE", Map.of(DEGREE_COURSE, degreeCourse.id())));
    }

    @Override
    @Transactional
    public void add(DegreeCourseId degreeCourse, CourseId course, CourseId prerequisite) {
        DataAccessGuard.run(SAVE_ERROR, () -> jdbc.update("""
            INSERT INTO academic.course_prerequisites (degree_course_id, course_id, prerequisite_id)
            VALUES (:degreeCourse, :course, :prerequisite)
            ON CONFLICT DO NOTHING
            """, Map.of(DEGREE_COURSE, degreeCourse.id(), COURSE, course.id(), PREREQUISITE, prerequisite.id())));
    }

    @Override
    @Transactional
    public void remove(CourseId course, CourseId prerequisite) {
        DataAccessGuard.run(SAVE_ERROR, () -> jdbc.update(
            "DELETE FROM academic.course_prerequisites WHERE course_id = :course AND prerequisite_id = :prerequisite",
            Map.of(COURSE, course.id(), PREREQUISITE, prerequisite.id())));
    }

    private Map<CourseId, Set<CourseId>> find(String sql, Map<String, ?> parameters) {
        return DataAccessGuard.call(FIND_ERROR, () -> {
            Map<CourseId, Set<CourseId>> found = new HashMap<>();
            jdbc.query(sql, parameters, row -> {
                found.computeIfAbsent(new CourseId(row.getObject("course_id", UUID.class)), id -> new HashSet<>())
                    .add(new CourseId(row.getObject("prerequisite_id", UUID.class)));
            });
            return found;
        });
    }
}
