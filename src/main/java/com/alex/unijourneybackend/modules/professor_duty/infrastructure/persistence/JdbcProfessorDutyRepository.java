package com.alex.unijourneybackend.modules.professor_duty.infrastructure.persistence;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.infrastructure.persistence.DataAccessGuard;
import com.alex.unijourneybackend.modules.degree_course.domain.enums.DegreeType;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.professor_duty.application.port.out.ProfessorDutyRepositoryPort;
import com.alex.unijourneybackend.modules.professor_duty.application.readmodel.MyDutyView;
import com.alex.unijourneybackend.modules.professor_duty.domain.model.Duty;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** Plain SQL: a duty is three keys, without a life of its own to map. */
@Repository
@Transactional(readOnly = true)
public class JdbcProfessorDutyRepository implements ProfessorDutyRepositoryPort {

    private static final String FIND_ERROR = "Database error while fetching the duties of the professors.";
    private static final String SAVE_ERROR = "Database error while changing the duties of the professors.";
    private static final String DEGREE_COURSE = "degreeCourse";
    private static final String DUTY = "duty";
    private static final String PROFESSOR = "professor";
    /**
     * The removed profiles stay in the table. A duty this version does not know was given by a later one, before going back to this:
     * left out, or no list with it could be read.
     */
    private static final String HELD = "people.professor_duties d JOIN people.professors p ON p.id = d.professor_id AND NOT p.deleted AND d.duty IN ("
        + Arrays.stream(Duty.values()).map(duty -> "'" + duty.name() + "'").collect(Collectors.joining(", ")) + ") ";

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcProfessorDutyRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void add(DegreeCourseId degreeCourse, Duty duty, UserId professor) {
        DataAccessGuard.run(SAVE_ERROR, () -> jdbc.update("""
            INSERT INTO people.professor_duties (degree_course_id, duty, professor_id)
            VALUES (:degreeCourse, :duty, :professor)
            ON CONFLICT DO NOTHING
            """, keys(degreeCourse, duty, professor)));
    }

    @Override
    @Transactional
    public void remove(DegreeCourseId degreeCourse, Duty duty, UserId professor) {
        DataAccessGuard.run(SAVE_ERROR, () -> jdbc.update("""
            DELETE FROM people.professor_duties
            WHERE degree_course_id = :degreeCourse AND duty = :duty AND professor_id = :professor
            """, keys(degreeCourse, duty, professor)));
    }

    @Override
    @Transactional
    public void removeAll(UserId professor) {
        DataAccessGuard.run(SAVE_ERROR, () -> jdbc.update(
            "DELETE FROM people.professor_duties WHERE professor_id = :professor", Map.of(PROFESSOR, professor.id())));
    }

    @Override
    public boolean exists(UserId professor, Duty duty, DegreeCourseId degreeCourse) {
        return DataAccessGuard.call(FIND_ERROR, () -> Boolean.TRUE.equals(jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM " + HELD
                + "WHERE d.degree_course_id = :degreeCourse AND d.duty = :duty AND d.professor_id = :professor)",
            keys(degreeCourse, duty, professor), Boolean.class)));
    }

    @Override
    public Map<Duty, List<UserId>> findByDegreeCourse(DegreeCourseId degreeCourse) {
        return DataAccessGuard.call(FIND_ERROR, () -> {
            Map<Duty, List<UserId>> found = new EnumMap<>(Duty.class);
            jdbc.query("SELECT d.duty, d.professor_id FROM " + HELD + "WHERE d.degree_course_id = :degreeCourse ORDER BY d.professor_id",
                Map.of(DEGREE_COURSE, degreeCourse.id()), row -> {
                    found.computeIfAbsent(Duty.valueOf(row.getString(DUTY)), duty -> new ArrayList<>())
                        .add(new UserId(row.getObject("professor_id", UUID.class)));
                });
            return found;
        });
    }

    @Override
    public List<MyDutyView> findByProfessor(UserId professor) {
        return DataAccessGuard.call(FIND_ERROR, () -> jdbc.query(
            "SELECT d.duty, c.id, c.name, c.graduation_class FROM " + HELD
                + "JOIN academic.degree_courses c ON c.id = d.degree_course_id WHERE d.professor_id = :professor ORDER BY c.name, d.duty",
            Map.of(PROFESSOR, professor.id()),
            (row, index) -> new MyDutyView(Duty.valueOf(row.getString(DUTY)), row.getString("id"), row.getString("name"),
                DegreeType.valueOf(row.getString("graduation_class")))));
    }

    private static Map<String, Object> keys(DegreeCourseId degreeCourse, Duty duty, UserId professor) {
        return Map.of(DEGREE_COURSE, degreeCourse.id(), DUTY, duty.name(), PROFESSOR, professor.id());
    }
}
