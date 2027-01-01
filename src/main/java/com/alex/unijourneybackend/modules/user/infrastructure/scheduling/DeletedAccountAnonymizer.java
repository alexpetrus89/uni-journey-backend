package com.alex.unijourneybackend.modules.user.infrastructure.scheduling;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;

/**
 * GDPR storage limitation: an account deleted (soft) more than {@code
 * app.privacy.deleted-account-anonymize-after} ago (2 years by default) loses its personal data.
 * <p>
 * The row stays, because profiles, registers and the exam history point to it, but name, e-mail,
 * tax code, birth date, address and phone are overwritten, the password and its history are gone,
 * and the sign-in is disabled. Exam records keep the register and the name snapshot: they are
 * academic records the university must keep.
 * <p>
 * "Deleted since" is the last change of the deleted row ({@code updated_at}): nothing changes a
 * deleted account afterwards.
 */
@Component
public class DeletedAccountAnonymizer {

    private static final Logger log = LoggerFactory.getLogger(DeletedAccountAnonymizer.class);

    static final String ANONYMIZED_DOMAIN = "@anonymized.invalid";

    private final NamedParameterJdbcTemplate jdbc;
    private final Duration after;
    private final Clock clock;

    @Autowired
    public DeletedAccountAnonymizer(
        NamedParameterJdbcTemplate jdbc,
        @Value("${app.privacy.deleted-account-anonymize-after:P730D}") Duration after
    ) {
        this(jdbc, after, Clock.systemUTC());
    }

    DeletedAccountAnonymizer(NamedParameterJdbcTemplate jdbc, Duration after, Clock clock) {
        this.jdbc = jdbc;
        this.after = after;
        this.clock = clock;
    }

    @Scheduled(cron = "${app.privacy.cron:0 45 3 * * ?}")
    @SchedulerLock(name = "deleted-account-anonymizer", lockAtLeastFor = "PT1M")
    @Transactional
    public int anonymize() {
        List<UUID> ids = jdbc.queryForList("""
            SELECT id FROM auth.users
            WHERE deleted = true AND updated_at < :cutoff AND username NOT LIKE '%' || :domain
            FOR UPDATE
            """,
            new MapSqlParameterSource("cutoff", Timestamp.from(clock.instant().minus(after))).addValue("domain", ANONYMIZED_DOMAIN),
            UUID.class);
        if (ids.isEmpty()) return 0;

        MapSqlParameterSource params = new MapSqlParameterSource("ids", ids).addValue("domain", ANONYMIZED_DOMAIN);
        jdbc.update("DELETE FROM auth.password_history WHERE credentials IN (:ids)", params);
        jdbc.update("DELETE FROM auth.password_reset_tokens WHERE user_id IN (:ids)", params);
        jdbc.update("DELETE FROM auth.federated_identities WHERE user_id IN (:ids)", params);
        jdbc.update("DELETE FROM auth.second_factors WHERE account_id IN (:ids)", params);   // recovery codes, passkeys: cascade
        jdbc.update("DELETE FROM academic.degree_change_requests WHERE account_id IN (:ids)", params);   // free texts and files
        jdbc.update("DELETE FROM academic.credit_recognitions WHERE account_id IN (:ids)", params);   // what the professor wrote
        jdbc.update("DELETE FROM people.external_degrees WHERE account_id IN (:ids)", params);
        jdbc.update("""
            UPDATE auth.credentials
            SET password = '!', enabled = false, locked = true, failed_login_attempts = 0, last_failed_login = NULL
            WHERE user_id IN (:ids)
            """, params);
        jdbc.update("""
            UPDATE auth.users
            SET username   = 'deleted-' || left(id::text, 8) || :domain,
                tax_code   = 'ANON' || upper(left(replace(id::text, '-', ''), 12)),
                document_kind = NULL, document_country = NULL, document_number = NULL,
                first_name = 'Deleted',
                last_name  = 'Account',
                dob        = DATE '1900-01-01',
                street     = '-',
                city       = '-',
                country    = '-',
                zip_code   = '00000',
                postal_code = NULL,
                phone      = NULL,
                version    = version + 1
            WHERE id IN (:ids)
            """, params);
        log.info("Anonymized {} accounts deleted more than {} days ago", ids.size(), after.toDays());
        return ids.size();
    }
}
