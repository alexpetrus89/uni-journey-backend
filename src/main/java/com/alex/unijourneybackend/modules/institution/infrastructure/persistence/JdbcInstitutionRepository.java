package com.alex.unijourneybackend.modules.institution.infrastructure.persistence;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.domain.exception.ConcurrentUpdateException;
import com.alex.unijourneybackend.common.infrastructure.persistence.DataAccessGuard;
import com.alex.unijourneybackend.modules.institution.application.api.InstitutionLogo;
import com.alex.unijourneybackend.modules.institution.application.port.out.InstitutionRepositoryPort;
import com.alex.unijourneybackend.modules.institution.application.readmodel.InstitutionSettings;
import com.alex.unijourneybackend.modules.institution.domain.model.BrandColor;
import com.alex.unijourneybackend.modules.institution.domain.model.Institution;
import com.alex.unijourneybackend.modules.institution.domain.model.Language;
import com.alex.unijourneybackend.modules.institution.domain.model.Logo;
import com.alex.unijourneybackend.modules.institution.domain.model.Notice;
import com.alex.unijourneybackend.modules.institution.domain.model.NoticeLevel;

/** Plain SQL: one row for the university, a few for its notices. */
@Repository
@Transactional(readOnly = true)
public class JdbcInstitutionRepository implements InstitutionRepositoryPort {

    private static final String FIND_ERROR = "Database error while reading the profile of the university.";
    private static final String SAVE_ERROR = "Database error while changing the profile of the university.";
    private static final String NOTICE_COLUMNS = "SELECT id, level, text_it, text_en, starts_on, ends_on FROM academic.institution_notices ";
    private static final RowMapper<Notice> NOTICE = (row, index) -> new Notice(row.getObject("id", UUID.class),
        NoticeLevel.valueOf(row.getString("level")), row.getString("text_it"), row.getString("text_en"),
        row.getObject("starts_on", LocalDate.class), row.getObject("ends_on", LocalDate.class));

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcInstitutionRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public InstitutionSettings find() {
        return DataAccessGuard.call(FIND_ERROR, () -> jdbc.queryForObject("""
            SELECT name, english_name, short_name, color, address, phone, email, website, language, logo_version, version
            FROM academic.institution
            """, Map.of(), (row, index) -> new InstitutionSettings(
                new Institution(row.getString("name"), row.getString("english_name"), row.getString("short_name"),
                    new BrandColor(row.getString("color")), row.getString("address"), row.getString("phone"), row.getString("email"),
                    row.getString("website"), Language.valueOf(row.getString("language"))),
                row.getString("logo_version"), row.getLong("version"))));
    }

    @Override
    @Transactional
    public void update(Institution institution, long version) {
        int updated = DataAccessGuard.call(SAVE_ERROR, () -> jdbc.update("""
            UPDATE academic.institution
            SET name = :name, english_name = :englishName, short_name = :shortName, color = :color, address = :address, phone = :phone,
                email = :email, website = :website, language = :language, version = version + 1
            WHERE version = :version
            """, new MapSqlParameterSource()
                .addValue("name", institution.name())
                .addValue("englishName", institution.englishName())
                .addValue("shortName", institution.shortName())
                .addValue("color", institution.color().value())
                .addValue("address", institution.address())
                .addValue("phone", institution.phone())
                .addValue("email", institution.email())
                .addValue("website", institution.website())
                .addValue("language", institution.language().name())
                .addValue("version", version)));
        if (updated == 0) throw new ConcurrentUpdateException(null);
    }

    @Override
    public Optional<InstitutionLogo> findLogo() {
        return DataAccessGuard.call(FIND_ERROR, () -> jdbc.query(
            "SELECT logo_type, logo FROM academic.institution WHERE logo IS NOT NULL", Map.of(),
            (row, index) -> new InstitutionLogo(row.getString("logo_type"), row.getBytes("logo"))).stream().findFirst());
    }

    /** The version of the profile stays: the logo is saved on its own, and does not undo what somebody is writing. */
    @Override
    @Transactional
    public void saveLogo(Logo logo, String logoVersion) {
        DataAccessGuard.run(SAVE_ERROR, () -> jdbc.update(
            "UPDATE academic.institution SET logo = :logo, logo_type = :type, logo_version = :version",
            Map.of("logo", logo.content(), "type", logo.mediaType(), "version", logoVersion)));
    }

    @Override
    @Transactional
    public void removeLogo() {
        DataAccessGuard.run(SAVE_ERROR, () -> jdbc.update(
            "UPDATE academic.institution SET logo = NULL, logo_type = NULL, logo_version = NULL", Map.of()));
    }

    @Override
    public List<Notice> findNotices() {
        return DataAccessGuard.call(FIND_ERROR, () -> jdbc.query(NOTICE_COLUMNS + "ORDER BY starts_on DESC, ends_on DESC, id", NOTICE));
    }

    @Override
    public List<Notice> findNoticesOn(LocalDate day) {
        return DataAccessGuard.call(FIND_ERROR, () -> jdbc.query(
            NOTICE_COLUMNS + "WHERE :day BETWEEN starts_on AND ends_on ORDER BY (level = 'WARNING') DESC, starts_on DESC, id",
            Map.of("day", day), NOTICE));
    }

    @Override
    public boolean noticeExists(UUID id) {
        return DataAccessGuard.call(FIND_ERROR, () -> Boolean.TRUE.equals(jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM academic.institution_notices WHERE id = :id)", Map.of("id", id), Boolean.class)));
    }

    @Override
    public int countNotices() {
        Integer count = DataAccessGuard.call(FIND_ERROR, () -> jdbc.queryForObject(
            "SELECT count(*) FROM academic.institution_notices", Map.of(), Integer.class));
        return count == null ? 0 : count;
    }

    @Override
    @Transactional
    public void saveNotice(Notice notice) {
        DataAccessGuard.run(SAVE_ERROR, () -> jdbc.update("""
            INSERT INTO academic.institution_notices (id, level, text_it, text_en, starts_on, ends_on)
            VALUES (:id, :level, :italian, :english, :startsOn, :endsOn)
            ON CONFLICT (id) DO UPDATE SET level = excluded.level, text_it = excluded.text_it, text_en = excluded.text_en,
                starts_on = excluded.starts_on, ends_on = excluded.ends_on
            """, Map.of("id", notice.id(), "level", notice.level().name(), "italian", notice.italian(), "english", notice.english(),
                "startsOn", notice.startsOn(), "endsOn", notice.endsOn())));
    }

    @Override
    @Transactional
    public void deleteNotice(UUID id) {
        DataAccessGuard.run(SAVE_ERROR, () -> jdbc.update("DELETE FROM academic.institution_notices WHERE id = :id", Map.of("id", id)));
    }
}
