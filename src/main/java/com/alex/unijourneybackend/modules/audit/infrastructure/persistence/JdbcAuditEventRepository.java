package com.alex.unijourneybackend.modules.audit.infrastructure.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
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

    private static final TypeReference<Map<String, String>> DETAILS = new TypeReference<>() {};

    private static final String INSERT = """
        INSERT INTO audit.audit_event
            (id, occurred_at, actor, actor_role, action, target_type, target_id, outcome, error_code, client_ip, details)
        VALUES
            (:id, :occurredAt, :actor, :actorRole, :action, :targetType, :targetId, :outcome, :errorCode, :clientIp,
             CAST(:details AS jsonb))
        """;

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
            .addValue("actor", entry.actor())
            .addValue("actorRole", entry.actorRole())
            .addValue("action", entry.action())
            .addValue("targetType", entry.target() == null ? null : entry.target().type())
            .addValue("targetId", entry.target() == null ? null : entry.target().id())
            .addValue("outcome", entry.outcome().name())
            .addValue("errorCode", entry.errorCode())
            .addValue("clientIp", entry.clientIp())
            .addValue("details", entry.details().isEmpty() ? null : mapper.writeValueAsString(entry.details()));
        DataAccessGuard.run("Failed to append audit record", () -> jdbc.update(INSERT, params));
    }

    @Override
    public PageResult<AuditEntryView> search(AuditSearch search, PageQuery page) {
        List<String> where = new ArrayList<>();
        MapSqlParameterSource params = new MapSqlParameterSource();
        if (hasText(search.actor())) {
            where.add("actor ILIKE :actor");
            params.addValue("actor", "%" + escapeLike(search.actor().trim()) + "%");
        }
        if (hasText(search.action())) {
            where.add("action = :action");
            params.addValue("action", search.action().trim());
        }
        if (hasText(search.targetType())) {
            where.add("target_type = :targetType");
            params.addValue("targetType", search.targetType().trim());
        }
        if (hasText(search.targetId())) {
            where.add("target_id ILIKE :targetId");
            params.addValue("targetId", "%" + escapeLike(search.targetId().trim()) + "%");
        }
        if (hasText(search.outcome())) {
            where.add("outcome = :outcome");
            params.addValue("outcome", search.outcome().trim());
        }
        if (search.from() != null) {
            where.add("occurred_at >= :from");
            params.addValue("from", Timestamp.from(search.from()));
        }
        if (search.to() != null) {
            where.add("occurred_at < :to");
            params.addValue("to", Timestamp.from(search.to()));
        }
        String filter = where.isEmpty() ? "" : " WHERE " + String.join(" AND ", where);

        params.addValue("limit", page.size()).addValue("offset", (long) page.page() * page.size());
        return DataAccessGuard.call("Failed to search audit records", () -> {
            Long total = jdbc.queryForObject("SELECT count(*) FROM audit.audit_event" + filter, params, Long.class);
            List<AuditEntryView> rows = jdbc.query(
                "SELECT * FROM audit.audit_event" + filter + " ORDER BY occurred_at DESC, id LIMIT :limit OFFSET :offset",
                params, (rs, i) -> toView(rs));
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
        return DataAccessGuard.call("Failed to purge audit records", () -> jdbc.update(
            "DELETE FROM audit.audit_event WHERE occurred_at < :cutoff",
            new MapSqlParameterSource("cutoff", Timestamp.from(cutoff))));
    }

    private AuditEntryView toView(ResultSet rs) throws SQLException {
        String details = rs.getString("details");
        return new AuditEntryView(
            rs.getObject("id", UUID.class),
            rs.getTimestamp("occurred_at").toInstant(),
            rs.getString("actor"),
            rs.getString("actor_role"),
            rs.getString("action"),
            rs.getString("target_type"),
            rs.getString("target_id"),
            rs.getString("outcome"),
            rs.getString("error_code"),
            rs.getString("client_ip"),
            details == null ? Map.of() : mapper.readValue(details, DETAILS));
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    /** The user's text is matched literally: % and _ lose their LIKE meaning. */
    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
