package com.alex.unijourneybackend.modules.curriculum.infrastructure.persistence;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.infrastructure.persistence.DataAccessGuard;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.curriculum.application.port.out.CurriculumRepositoryPort;
import com.alex.unijourneybackend.modules.curriculum.domain.model.Composition;
import com.alex.unijourneybackend.modules.curriculum.domain.model.Curriculum;
import com.alex.unijourneybackend.modules.curriculum.domain.model.Curriculum.ElectiveSlot;
import com.alex.unijourneybackend.modules.curriculum.domain.model.CurriculumId;
import com.alex.unijourneybackend.modules.curriculum.domain.model.PublishedCurriculum;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;

/** Plain SQL: a curriculum is written whole and read whole. */
@Repository
@Transactional(readOnly = true)
public class JdbcCurriculumRepository implements CurriculumRepositoryPort {

    private static final String FIND_ERROR = "Database error while fetching the curricula.";
    private static final String SAVE_ERROR = "Database error while changing the curricula.";
    private static final String DEGREE_COURSE = "degreeCourse";
    private static final String CURRICULUM = "curriculum";

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcCurriculumRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** One statement sees one snapshot; three would mix the courses of one version with the slots of the next. */
    @Override
    public List<PublishedCurriculum> findByDegreeCourse(DegreeCourseId degreeCourse) {
        return DataAccessGuard.call(FIND_ERROR, () -> jdbc.query("""
            SELECT c.id, c.name, c.description, c.withdrawn_at, jsonb_build_object(
                'courses', coalesce((
                    SELECT jsonb_agg(jsonb_build_object('course', cc.course_id, 'year', cc.year_of_study))
                    FROM academic.curriculum_courses cc WHERE cc.curriculum_id = c.id), '[]'),
                'slots', coalesce((
                    SELECT jsonb_agg(jsonb_build_object('year', s.year_of_study, 'semester', s.semester, 'cfu', s.cfu, 'options', coalesce((
                        SELECT jsonb_agg(o.course_id) FROM academic.curriculum_slot_options o WHERE o.slot_id = s.id), '[]')) ORDER BY s.position)
                    FROM academic.curriculum_slots s WHERE s.curriculum_id = c.id), '[]')) AS content
            FROM academic.curricula c WHERE c.degree_course_id = :degreeCourse ORDER BY c.position
            """, Map.of(DEGREE_COURSE, degreeCourse.id()), (row, n) -> {
                Composition composition = CompositionJson.read(row.getString("content"));
                Timestamp withdrawnAt = row.getTimestamp("withdrawn_at");
                return new PublishedCurriculum(
                    new CurriculumId(row.getObject("id", UUID.class)),
                    new Curriculum(degreeCourse, row.getString("name"), row.getString("description"), composition.courses(), composition.slots()),
                    withdrawnAt == null ? null : withdrawnAt.toInstant());
            }));
    }

    @Override
    public Optional<DegreeCourseId> findDegreeCourseOf(CurriculumId id) {
        return DataAccessGuard.call(FIND_ERROR, () -> jdbc.queryForList(
            "SELECT degree_course_id FROM academic.curricula WHERE id = :curriculum", Map.of(CURRICULUM, id.id()), UUID.class)
            .stream().map(DegreeCourseId::new).findFirst());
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
    public void publish(CurriculumId id, Curriculum curriculum) {
        DataAccessGuard.run(SAVE_ERROR, () -> {
            jdbc.update("""
                INSERT INTO academic.curricula (id, degree_course_id, name, description, position)
                SELECT :curriculum, :degreeCourse, :name, :description, coalesce(max(position), 0) + 1
                FROM academic.curricula WHERE degree_course_id = :degreeCourse
                ON CONFLICT (id) DO UPDATE SET description = excluded.description
                """, new MapSqlParameterSource(CURRICULUM, id.id())
                    .addValue(DEGREE_COURSE, curriculum.degreeCourseId().id())
                    .addValue("name", curriculum.name())
                    .addValue("description", curriculum.description()));
            jdbc.update("DELETE FROM academic.curriculum_courses WHERE curriculum_id = :curriculum", Map.of(CURRICULUM, id.id()));
            jdbc.update("DELETE FROM academic.curriculum_slots WHERE curriculum_id = :curriculum", Map.of(CURRICULUM, id.id()));
            jdbc.batchUpdate("""
                INSERT INTO academic.curriculum_courses (curriculum_id, course_id, degree_course_id, year_of_study)
                VALUES (:curriculum, :course, :degreeCourse, :year)
                """, curriculum.courses().stream().map(planned -> new MapSqlParameterSource(CURRICULUM, id.id())
                    .addValue("course", planned.courseId().id())
                    .addValue(DEGREE_COURSE, curriculum.degreeCourseId().id())
                    .addValue("year", planned.yearOfStudy())).toArray(MapSqlParameterSource[]::new));
            for (int position = 1; position <= curriculum.slots().size(); position++)
                addSlot(id, position, curriculum.slots().get(position - 1));
        });
    }

    private void addSlot(CurriculumId curriculum, int position, ElectiveSlot slot) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
            INSERT INTO academic.curriculum_slots (id, curriculum_id, position, year_of_study, semester, cfu)
            VALUES (:id, :curriculum, :position, :year, :semester, :cfu)
            """, Map.of("id", id, CURRICULUM, curriculum.id(), "position", position,
                "year", slot.yearOfStudy(), "semester", slot.semester(), "cfu", slot.cfu()));
        jdbc.batchUpdate("INSERT INTO academic.curriculum_slot_options (slot_id, course_id) VALUES (:slot, :course)",
            slot.options().stream().map(CourseId::id)
                .map(course -> new MapSqlParameterSource("slot", id).addValue("course", course)).toArray(MapSqlParameterSource[]::new));
    }

    @Override
    @Transactional
    public void changeWithdrawal(CurriculumId id, Instant withdrawnAt) {
        DataAccessGuard.run(SAVE_ERROR, () -> jdbc.update("UPDATE academic.curricula SET withdrawn_at = :at WHERE id = :curriculum",
            new MapSqlParameterSource(CURRICULUM, id.id()).addValue("at", withdrawnAt == null ? null : Timestamp.from(withdrawnAt))));
    }
}
