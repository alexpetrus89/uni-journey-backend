package com.alex.unijourneybackend.modules.audit.infrastructure.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import com.alex.unijourneybackend.common.application.audit.AuditRecord;
import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.common.infrastructure.persistence.DataAccessGuard;
import com.alex.unijourneybackend.modules.audit.application.port.out.AuditEventRepositoryPort;
import com.alex.unijourneybackend.modules.audit.application.readmodel.AuditEntryView;
import com.alex.unijourneybackend.modules.audit.application.readmodel.AuditSearch;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

/** audit.audit_event through plain JDBC: an append-only log needs no entity life cycle. */
@Repository
public class JdbcAuditEventRepository implements AuditEventRepositoryPort {

    private static final String ACTOR = "actor";
    private static final String ACTION = "action";
    private static final String TARGET_TYPE = "targetType";
    private static final String TARGET_ID = "targetId";
    private static final String OUTCOME = "outcome";
    private static final TypeReference<Map<String, String>> DETAILS = new TypeReference<>() {};

    private static final String INSERT = """
        INSERT INTO audit.audit_event
            (id, occurred_at, actor, actor_role, action, target_type, target_id, outcome, error_code, client_ip, details)
        VALUES
            (:id, :occurredAt, :actor, :actorRole, :action, :targetType, :targetId, :outcome, :errorCode, :clientIp,
             CAST(:details AS jsonb))
        """;

    /** Static on purpose: a null parameter switches its filter off (the casts give Postgres its type). */
    private static final String SEARCH_FILTER = """
         WHERE (CAST(:actor AS text) IS NULL OR actor ILIKE CAST(:actor AS text))
           AND (CAST(:action AS text) IS NULL OR action = CAST(:action AS text))
           AND (CAST(:targetType AS text) IS NULL OR target_type = CAST(:targetType AS text))
           AND (CAST(:targetId AS text) IS NULL OR target_id ILIKE CAST(:targetId AS text))
           AND (CAST(:outcome AS text) IS NULL OR outcome = CAST(:outcome AS text))
           AND (CAST(:from AS timestamptz) IS NULL OR occurred_at >= CAST(:from AS timestamptz))
           AND (CAST(:to AS timestamptz) IS NULL OR occurred_at < CAST(:to AS timestamptz))
        """;
    private static final String COUNT = "SELECT count(*) FROM audit.audit_event" + SEARCH_FILTER;
    private static final String SEARCH = "SELECT * FROM audit.audit_event" + SEARCH_FILTER
        + " ORDER BY occurred_at DESC, id LIMIT :limit OFFSET :offset";

    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper mapper;

    public JdbcAuditEventRepository(NamedParameterJdbcTemplate jdbc, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.mapper = mapper;
    }

    @Override
    public void append(AuditRecord entry) {
        MapSqlParameterSource params = new MapSqlParameterSource()
            .addValue("id", UUID.randomUUID())
            .addValue("occurredAt", Timestamp.from(entry.occurredAt()))
            .addValue(ACTOR, storable(entry.actor(), 255))
            .addValue("actorRole", storable(entry.actorRole(), 32))
            .addValue(ACTION, storable(entry.action(), 64))
            .addValue(TARGET_TYPE, entry.target() == null ? null : storable(entry.target().type(), 32))
            .addValue(TARGET_ID, entry.target() == null ? null : storable(entry.target().id(), 255))
            .addValue(OUTCOME, entry.outcome().name())
            .addValue("errorCode", storable(entry.errorCode(), 64))
            .addValue("clientIp", storable(entry.clientIp(), 64))
            .addValue("details", entry.details().isEmpty() ? null : mapper.writeValueAsString(storable(entry.details())));
        DataAccessGuard.run("Failed to append audit record", () -> jdbc.update(INSERT, params));
    }

    /**
     * The value as the table can hold it. Part of a record is typed by the caller (the username of a
     * refused sign-in, a course name): a value longer than its column, or with the character U+0000,
     * which PostgreSQL refuses in text and jsonb, would make the insert fail and the action leave no
     * trace (CWE-778). A shortened record is worth more than a missing one.
     */
    static String storable(String value, int maxLength) {
        if (value == null) return null;
        String text = value.replace('\0', '\uFFFD');
        if (text.length() <= maxLength) return text;
        // one place for the mark, and never half of a surrogate pair
        int end = maxLength - 1;
        if (Character.isHighSurrogate(text.charAt(end - 1))) end--;
        return text.substring(0, end) + '…';
    }

    private static Map<String, String> storable(Map<String, String> details) {
        Map<String, String> clean = new LinkedHashMap<>();
        details.forEach((key, value) -> clean.put(storable(key, 255), storable(value, 2000)));
        return clean;
    }

    @Override
    public PageResult<AuditEntryView> search(AuditSearch search, PageQuery page) {
        MapSqlParameterSource params = new MapSqlParameterSource()
            .addValue(ACTOR, containing(search.actor()))
            .addValue(ACTION, trimToNull(search.action()))
            .addValue(TARGET_TYPE, trimToNull(search.targetType()))
            .addValue(TARGET_ID, containing(search.targetId()))
            .addValue(OUTCOME, trimToNull(search.outcome()))
            .addValue("from", toTimestamp(search.from()))
            .addValue("to", toTimestamp(search.to()))
            .addValue("limit", page.size())
            .addValue("offset", (long) page.page() * page.size());
        return DataAccessGuard.call("Failed to search audit records", () -> {
            Long total = jdbc.queryForObject(COUNT, params, Long.class);
            List<AuditEntryView> rows = jdbc.query(SEARCH, params, (rs, i) -> toView(rs));
            return new PageResult<>(rows, total == null ? 0 : total);
        });
    }

    @Override
    public List<AuditEntryView> concerning(String username, String accountId, int limit) {
        MapSqlParameterSource params = new MapSqlParameterSource("username", username)
            .addValue("accountId", accountId).addValue("limit", limit);
        return DataAccessGuard.call("Failed to read the audit history of an account", () -> jdbc.query("""
            SELECT * FROM audit.audit_event
            WHERE actor = :username OR (target_type = 'ACCOUNT' AND target_id IN (:username, :accountId))
            ORDER BY occurred_at DESC LIMIT :limit
            """, params, (rs, i) -> toView(rs)));
    }

    @Override
    public List<String> actions() {
        return DataAccessGuard.call("Failed to list audit actions", () ->
            jdbc.queryForList("SELECT DISTINCT action FROM audit.audit_event ORDER BY action", Map.of(), String.class));
    }

    @Override
    public int deleteOlderThan(Instant cutoff) {
        return DataAccessGuard.call("Failed to purge audit records", () -> {
            // the backend may not delete from the table (V28): the function may, and only old records
            Integer deleted = jdbc.queryForObject("SELECT audit.purge_audit_event(:cutoff)",
                new MapSqlParameterSource("cutoff", Timestamp.from(cutoff)), Integer.class);
            return deleted == null ? 0 : deleted;
        });
    }

    private AuditEntryView toView(ResultSet rs) throws SQLException {
        String details = rs.getString("details");
        return new AuditEntryView(
            rs.getObject("id", UUID.class),
            rs.getTimestamp("occurred_at").toInstant(),
            rs.getString(ACTOR),
            rs.getString("actor_role"),
            rs.getString(ACTION),
            rs.getString("target_type"),
            rs.getString("target_id"),
            rs.getString(OUTCOME),
            rs.getString("error_code"),
            rs.getString("client_ip"),
            details == null ? Map.of() : mapper.readValue(details, DETAILS));
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static String containing(String value) {
        String text = trimToNull(value);
        return text == null ? null : "%" + escapeLike(text) + "%";
    }

    private static Timestamp toTimestamp(Instant instant) {
        return instant == null ? null : Timestamp.from(instant);
    }

    /** The user's text is matched literally: % and _ lose their LIKE meaning. */
    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }


}
