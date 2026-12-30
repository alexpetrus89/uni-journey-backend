package com.alex.unijourneybackend.modules.curriculum.infrastructure.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.infrastructure.persistence.DataAccessGuard;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.curriculum.application.port.out.CurriculumRepositoryPort;
import com.alex.unijourneybackend.modules.curriculum.domain.model.Curriculum;
import com.alex.unijourneybackend.modules.curriculum.domain.model.Curriculum.ElectiveSlot;
import com.alex.unijourneybackend.modules.curriculum.domain.model.Curriculum.PlannedCourse;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;

/** Plain SQL, read only: today curricula are written by the migrations, like the courses. */
@Repository
@Transactional(readOnly = true)
public class JdbcCurriculumRepository implements CurriculumRepositoryPort {

    private static final String ERROR = "Database error while fetching the curricula.";
    private static final String DEGREE_COURSE = "degreeCourse";

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcCurriculumRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Curriculum> findByDegreeCourse(DegreeCourseId degreeCourse) {
        return DataAccessGuard.call(ERROR, () -> {
            Map<String, UUID> parameters = Map.of(DEGREE_COURSE, degreeCourse.id());
            Map<UUID, List<PlannedCourse>> courses = courses(parameters);
            Map<UUID, List<ElectiveSlot>> slots = slots(parameters);
            return jdbc.query("""
                SELECT id, name, description FROM academic.curricula
                WHERE degree_course_id = :degreeCourse ORDER BY position
                """, parameters, (row, n) -> {
                    UUID id = id(row, "id");
                    return new Curriculum(degreeCourse, row.getString("name"), row.getString("description"),
                        courses.getOrDefault(id, List.of()), slots.getOrDefault(id, List.of()));
                });
        });
    }

    private Map<UUID, List<PlannedCourse>> courses(Map<String, UUID> parameters) {
        Map<UUID, List<PlannedCourse>> found = new LinkedHashMap<>();
        jdbc.query("""
            SELECT curriculum_id, course_id, year_of_study FROM academic.curriculum_courses
            WHERE degree_course_id = :degreeCourse
            """, parameters, row -> {
                found.computeIfAbsent(id(row, "curriculum_id"), key -> new ArrayList<>())
                    .add(new PlannedCourse(new CourseId(id(row, "course_id")), row.getObject("year_of_study", Integer.class)));
            });
        return found;
    }

    private Map<UUID, List<ElectiveSlot>> slots(Map<String, UUID> parameters) {
        Map<UUID, Set<CourseId>> options = new LinkedHashMap<>();
        jdbc.query("""
            SELECT o.slot_id, o.course_id FROM academic.curriculum_slot_options o
            JOIN academic.curriculum_slots s ON s.id = o.slot_id
            JOIN academic.curricula c ON c.id = s.curriculum_id
            WHERE c.degree_course_id = :degreeCourse
            """, parameters, row -> {
                options.computeIfAbsent(id(row, "slot_id"), key -> new HashSet<>()).add(new CourseId(id(row, "course_id")));
            });
        Map<UUID, List<ElectiveSlot>> found = new LinkedHashMap<>();
        jdbc.query("""
            SELECT s.id, s.curriculum_id, s.year_of_study, s.semester, s.cfu FROM academic.curriculum_slots s
            JOIN academic.curricula c ON c.id = s.curriculum_id
            WHERE c.degree_course_id = :degreeCourse ORDER BY s.position
            """, parameters, row -> {
                found.computeIfAbsent(id(row, "curriculum_id"), key -> new ArrayList<>())
                    .add(new ElectiveSlot(row.getInt("year_of_study"), row.getInt("semester"), row.getInt("cfu"),
                        options.getOrDefault(id(row, "id"), Set.of())));
            });
        return found;
    }

    private static UUID id(ResultSet row, String column) throws SQLException {
        return row.getObject(column, UUID.class);
    }
}
