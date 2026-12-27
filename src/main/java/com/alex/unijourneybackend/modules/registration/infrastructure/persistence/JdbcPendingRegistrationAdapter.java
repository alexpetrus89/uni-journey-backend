package com.alex.unijourneybackend.modules.registration.infrastructure.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.infrastructure.persistence.DataAccessGuard;
import com.alex.unijourneybackend.modules.registration.application.port.out.PendingRegistrationRepositoryPort;
import com.alex.unijourneybackend.modules.registration.domain.model.PendingRegistration;
import com.alex.unijourneybackend.modules.registration.domain.model.RegistrationData;

import tools.jackson.databind.ObjectMapper;

/** {@code auth.pending_registrations} (V18): the entered data as JSON, never a password. */
@Component
public class JdbcPendingRegistrationAdapter implements PendingRegistrationRepositoryPort {

    private static final String COLUMNS = "id, token_hash, payload, created_at, expires_at";
    private static final String ERROR = "Pending registrations are temporarily unavailable";

    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper mapper;

    public JdbcPendingRegistrationAdapter(NamedParameterJdbcTemplate jdbc, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.mapper = mapper;
    }

    @Override
    public void save(PendingRegistration registration) {
        DataAccessGuard.run(ERROR, () -> jdbc.update("""
            INSERT INTO auth.pending_registrations (token_hash, username, role, payload, created_at, expires_at)
            VALUES (:tokenHash, :username, :role, :payload, :createdAt, :expiresAt)
            """, new MapSqlParameterSource()
                .addValue("tokenHash", registration.tokenHash())
                .addValue("username", registration.data().username())
                .addValue("role", registration.data().role().name())
                .addValue("payload", mapper.writeValueAsString(registration.data()))
                .addValue("createdAt", Timestamp.from(registration.createdAt()))
                .addValue("expiresAt", Timestamp.from(registration.expiresAt()))));
    }

    @Override
    public Optional<PendingRegistration> findByTokenHash(String tokenHash) {
        return find("SELECT " + COLUMNS + " FROM auth.pending_registrations WHERE token_hash = :tokenHash", tokenHash);
    }

    @Override
    public Optional<PendingRegistration> findByTokenHashForUpdate(String tokenHash) {
        return find("SELECT " + COLUMNS + " FROM auth.pending_registrations WHERE token_hash = :tokenHash FOR UPDATE", tokenHash);
    }

    @Override
    public int deleteByUsername(String username) {
        return DataAccessGuard.call(ERROR, () -> jdbc.update(
            "DELETE FROM auth.pending_registrations WHERE username = :username",
            new MapSqlParameterSource("username", username)
        ));
    }

    @Override
    public int deleteExpired(Instant now) {
        return DataAccessGuard.call(ERROR, () -> jdbc.update(
            "DELETE FROM auth.pending_registrations WHERE expires_at <= :now",
            new MapSqlParameterSource("now", Timestamp.from(now)
        )));
    }

    private Optional<PendingRegistration> find(String sql, String tokenHash) {
        return DataAccessGuard.call(ERROR, () -> jdbc
            .query(sql, new MapSqlParameterSource("tokenHash", tokenHash), this::toDomain)
            .stream()
            .findFirst());
    }

    private PendingRegistration toDomain(ResultSet rs, int row) throws SQLException {
        return new PendingRegistration(
            rs.getLong("id"),
            rs.getString("token_hash"),
            mapper.readValue(rs.getString("payload"), RegistrationData.class),
            rs.getTimestamp("created_at").toInstant(),
            rs.getTimestamp("expires_at").toInstant());
    }


}
