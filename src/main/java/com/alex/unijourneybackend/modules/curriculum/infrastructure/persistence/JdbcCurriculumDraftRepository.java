package com.alex.unijourneybackend.modules.curriculum.infrastructure.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.infrastructure.persistence.DataAccessGuard;
import com.alex.unijourneybackend.modules.curriculum.application.port.out.CurriculumDraftRepositoryPort;
import com.alex.unijourneybackend.modules.curriculum.domain.model.CurriculumDraft;
import com.alex.unijourneybackend.modules.curriculum.domain.model.CurriculumId;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;

@Repository
@Transactional(readOnly = true)
public class JdbcCurriculumDraftRepository implements CurriculumDraftRepositoryPort {

    private static final String FIND_ERROR = "Database error while fetching the drafts of the curricula.";
    private static final String SAVE_ERROR = "Database error while saving the draft of a curriculum.";
    private static final String SELECT =
        "SELECT id, degree_course_id, name, description, content, version, updated_at FROM academic.curriculum_drafts WHERE ";

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcCurriculumDraftRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<CurriculumDraft> findById(CurriculumId id) {
        return DataAccessGuard.call(FIND_ERROR, () ->
            jdbc.query(SELECT + "id = :id", Map.of("id", id.id()), JdbcCurriculumDraftRepository::toDomain).stream().findFirst());
    }

    @Override
    public List<CurriculumDraft> findByDegreeCourse(DegreeCourseId degreeCourse) {
        return DataAccessGuard.call(FIND_ERROR, () -> jdbc.query(SELECT + "degree_course_id = :degreeCourse ORDER BY name",
            Map.of("degreeCourse", degreeCourse.id()), JdbcCurriculumDraftRepository::toDomain));
    }

    @Override
    @Transactional
    public void add(CurriculumDraft draft) {
        DataAccessGuard.run(SAVE_ERROR, () -> jdbc.update("""
            INSERT INTO academic.curriculum_drafts (id, degree_course_id, name, description, content, version, updated_at)
            VALUES (:id, :degreeCourse, :name, :description, CAST(:content AS jsonb), :version, :updatedAt)
            """, parameters(draft)));
    }

    @Override
    @Transactional
    public long update(CurriculumDraft draft) {
        return DataAccessGuard.call(SAVE_ERROR, () -> {
            int saved = jdbc.update("""
                UPDATE academic.curriculum_drafts
                SET name = :name, description = :description, content = CAST(:content AS jsonb), version = version + 1, updated_at = :updatedAt
                WHERE id = :id AND version = :version
                """, parameters(draft));
            requireSaved(saved, draft);
            return draft.version() + 1;
        });
    }

    @Override
    @Transactional
    public void delete(CurriculumDraft draft) {
        DataAccessGuard.run(SAVE_ERROR, () -> requireSaved(jdbc.update(
            "DELETE FROM academic.curriculum_drafts WHERE id = :id AND version = :version", parameters(draft)), draft));
    }

    private static void requireSaved(int rows, CurriculumDraft draft) {
        if (rows == 0)
            throw new OptimisticLockingFailureException("Draft '%s' is no longer at version %d".formatted(draft.id(), draft.version()));
    }

    private static MapSqlParameterSource parameters(CurriculumDraft draft) {
        return new MapSqlParameterSource("id", draft.id().id())
            .addValue("degreeCourse", draft.degreeCourseId().id())
            .addValue("name", draft.name())
            .addValue("description", draft.description())
            .addValue("content", CompositionJson.write(draft.composition()))
            .addValue("version", draft.version())
            .addValue("updatedAt", Timestamp.from(draft.updatedAt()));
    }

    private static CurriculumDraft toDomain(ResultSet row, int index) throws SQLException {
        return new CurriculumDraft(
            new CurriculumId(row.getObject("id", UUID.class)),
            new DegreeCourseId(row.getObject("degree_course_id", UUID.class)),
            row.getString("name"),
            row.getString("description"),
            CompositionJson.read(row.getString("content")),
            row.getLong("version"),
            row.getTimestamp("updated_at").toInstant());
    }
}
