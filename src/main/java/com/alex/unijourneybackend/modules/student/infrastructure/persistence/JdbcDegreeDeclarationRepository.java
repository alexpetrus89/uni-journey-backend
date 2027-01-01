package com.alex.unijourneybackend.modules.student.infrastructure.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.domain.exception.ConcurrentUpdateException;
import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.common.infrastructure.persistence.DataAccessGuard;
import com.alex.unijourneybackend.modules.student.application.port.out.DegreeDeclarationRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.enums.DeclarationStatus;
import com.alex.unijourneybackend.modules.student.domain.model.DegreeDeclaration;
import com.alex.unijourneybackend.modules.user.domain.valueobject.ExternalDegree;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** Plain SQL: one table, one row for each account. */
@Repository
@Transactional(readOnly = true)
public class JdbcDegreeDeclarationRepository implements DegreeDeclarationRepositoryPort {

    private static final String FIND_ERROR = "Database error while reading the declared degrees.";
    private static final String SAVE_ERROR = "Database error while saving a declared degree.";
    private static final RowMapper<DegreeDeclaration> DECLARATION = (row, index) -> new DegreeDeclaration(
        new UserId(row.getObject("account_id", UUID.class)),
        new ExternalDegree(row.getString("university"), row.getString("title"), row.getString("country"),
            row.getObject("awarded_on", LocalDate.class), row.getString("grade")),
        DeclarationStatus.valueOf(row.getString("status")),
        row.getString("reasons"),
        row.getTimestamp("declared_at").toInstant(),
        instant(row, "decided_at"),
        row.getLong("version"));
    /** Open master's careers only: in any other degree course nobody asks for the degree. */
    private static final String CONDITIONAL = """
        SELECT e.account_id
        FROM people.external_degrees e
        JOIN people.students s ON s.account_id = e.account_id AND s.status = 'ACTIVE' AND NOT s.deleted
        JOIN academic.degree_courses d ON d.id = s.degree_course_id AND d.graduation_class = 'MASTER'
        WHERE e.status <> 'VERIFIED'
        """;

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcDegreeDeclarationRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<DegreeDeclaration> findByAccount(UserId account) {
        return DataAccessGuard.call(FIND_ERROR, () -> jdbc.query(
            "SELECT * FROM people.external_degrees WHERE account_id = :account", Map.of("account", account.id()), DECLARATION)
            .stream().findFirst());
    }

    @Override
    public PageResult<DegreeDeclaration> findAll(PageQuery query) {
        return DataAccessGuard.call(FIND_ERROR, () -> new PageResult<>(
            jdbc.query("""
                SELECT * FROM people.external_degrees
                ORDER BY status <> 'DECLARED', CASE status WHEN 'DECLARED' THEN declared_at END, decided_at DESC, account_id
                LIMIT :size OFFSET :offset
                """, Map.of("size", query.size(), "offset", (long) query.page() * query.size()), DECLARATION),
            jdbc.queryForObject("SELECT count(*) FROM people.external_degrees", Map.of(), Long.class)));
    }

    @Override
    @Transactional
    public void create(DegreeDeclaration declaration) {
        DataAccessGuard.run(SAVE_ERROR, () -> jdbc.update("""
            INSERT INTO people.external_degrees (account_id, university, title, country, awarded_on, grade, status, reasons, declared_at, decided_at)
            VALUES (:account, :university, :title, :country, :awardedOn, :grade, :status, :reasons, :declaredAt, :decidedAt)
            """, parameters(declaration)));
    }

    @Override
    @Transactional
    public void update(DegreeDeclaration declaration) {
        int updated = DataAccessGuard.call(SAVE_ERROR, () -> jdbc.update("""
            UPDATE people.external_degrees
            SET university = :university, title = :title, country = :country, awarded_on = :awardedOn, grade = :grade, status = :status,
                reasons = :reasons, declared_at = :declaredAt, decided_at = :decidedAt, version = version + 1
            WHERE account_id = :account AND version = :version
            """, parameters(declaration).addValue("version", declaration.version())));
        if (updated == 0) throw new ConcurrentUpdateException(null);
    }

    @Override
    public Set<UserId> findConditionallyEnrolled() {
        return DataAccessGuard.call(FIND_ERROR, () -> new HashSet<>(
            jdbc.query(CONDITIONAL, (row, index) -> new UserId(row.getObject(1, UUID.class)))));
    }

    @Override
    public boolean isConditionallyEnrolled(UserId account) {
        return DataAccessGuard.call(FIND_ERROR, () -> !jdbc.queryForList(
            CONDITIONAL + " AND e.account_id = :account", Map.of("account", account.id()), UUID.class).isEmpty());
    }

    private static MapSqlParameterSource parameters(DegreeDeclaration declaration) {
        ExternalDegree degree = declaration.degree();
        return new MapSqlParameterSource("account", declaration.account().id())
            .addValue("university", degree.university())
            .addValue("title", degree.title())
            .addValue("country", degree.country())
            .addValue("awardedOn", degree.awardedOn())
            .addValue("grade", degree.grade())
            .addValue("status", declaration.status().name())
            .addValue("reasons", declaration.reasons())
            .addValue("declaredAt", timestamp(declaration.declaredAt()))
            .addValue("decidedAt", timestamp(declaration.decidedAt()));
    }

    private static Timestamp timestamp(Instant instant) { return instant == null ? null : Timestamp.from(instant); }

    private static Instant instant(ResultSet row, String column) throws SQLException {
        Timestamp value = row.getTimestamp(column);
        return value == null ? null : value.toInstant();
    }
}
