package com.alex.unijourneybackend.modules.institution.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.NoSuchElementException;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.alex.unijourneybackend.common.domain.exception.ConcurrentUpdateException;
import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.modules.institution.InstitutionFixtures;
import com.alex.unijourneybackend.modules.institution.application.readmodel.InstitutionSettings;
import com.alex.unijourneybackend.modules.institution.application.service.InstitutionAdministration;
import com.alex.unijourneybackend.modules.institution.domain.model.Language;
import com.alex.unijourneybackend.modules.institution.domain.model.Notice;
import com.alex.unijourneybackend.modules.institution.domain.model.NoticeLevel;
import com.alex.unijourneybackend.modules.institution.infrastructure.persistence.JdbcInstitutionRepository;

/** On a real Postgres without demonstration data, as a new installation, with transactions that commit. Requires Docker. */
@Testcontainers
@DataJpaTest(properties = {
    "spring.cloud.vault.enabled=false",
    "spring.config.on-not-found=ignore",
    "DB_URL=jdbc:postgresql://replaced-by-service-connection/unused",
    "spring.flyway.locations=classpath:db/migration"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({ InstitutionAdministration.class, JdbcInstitutionRepository.class, InstitutionAdministrationIntegrationTest.Config.class })
class InstitutionAdministrationIntegrationTest {

    private static final LocalDate TODAY = LocalDate.of(2027, 1, 10);

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7-alpine");

    @Autowired private InstitutionAdministration institution;
    @Autowired private JdbcTemplate jdbc;

    @TestConfiguration
    @EnableCaching
    static class Config {
        @Bean
        Clock clock() {
            return Clock.fixed(TODAY.atTime(23, 30).toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        }

        @Bean
        CacheManager cacheManager() {
            return new ConcurrentMapCacheManager(InstitutionAdministration.CACHE_NAME);
        }
    }

    @BeforeEach
    void noNotices() {
        jdbc.update("delete from academic.institution_notices");
    }

    @Test
    void aNewInstallationHasAProfileThatCannotBecomeTwo() {
        assertThat(institution.current().name()).isNotBlank();
        assertThatThrownBy(() -> jdbc.update("""
            insert into academic.institution (only_row, name, short_name, color, language) values (false, 'a', 'a', '#000000', 'IT')"""))
            .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("""
            insert into academic.institution (name, short_name, color, language) values ('a', 'a', '#000000', 'IT')"""))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void aChangeIsSeenAtOnceAndNeverOverwritesOneNotSeen() {
        institution.current();   // in the cache
        InstitutionSettings before = institution.settings();

        InstitutionSettings after = institution.update(InstitutionFixtures.levante(Language.IT), before.version());

        assertThat(after.institution()).isEqualTo(InstitutionFixtures.levante(Language.IT));
        assertThat(institution.current().phone()).isEqualTo("+39 080 111 1111");
        assertThat(institution.current().language()).isEqualTo("it");
        assertThatThrownBy(() -> institution.update(InstitutionFixtures.levante(Language.EN), before.version()))
            .isInstanceOf(ConcurrentUpdateException.class);
        assertThat(institution.current().language()).isEqualTo("it");
    }

    @Test
    void theLogoHasItsOwnVersionAndLeavesTheProfileAlone() {
        long version = institution.settings().version();
        assertThat(institution.logo()).isEmpty();

        String first = institution.changeLogo(InstitutionFixtures.image("png", 10, 10)).logoVersion();
        String second = institution.changeLogo(InstitutionFixtures.image("jpg", 10, 10)).logoVersion();

        assertThat(second).isNotNull().isNotEqualTo(first).isEqualTo(institution.current().logoVersion());
        assertThat(institution.logo()).get().satisfies(logo -> assertThat(logo.mediaType()).isEqualTo("image/jpeg"));
        assertThat(institution.settings().version()).isEqualTo(version);
        assertThat(institution.removeLogo().logoVersion()).isNull();
        assertThat(institution.logo()).isEmpty();
    }

    @Test
    void aNoticeIsShownFromItsFirstDayToItsLast() {
        institution.addNotice(notice("over", TODAY.minusDays(3), TODAY.minusDays(1)));
        institution.addNotice(notice("last day", TODAY.minusDays(3), TODAY));
        institution.addNotice(notice("first day", TODAY, TODAY.plusDays(3)));
        institution.addNotice(notice("to come", TODAY.plusDays(1), TODAY.plusDays(3)));

        assertThat(institution.noticesOfToday()).extracting(Notice::english).containsExactly("first day", "last day");
        assertThat(institution.notices()).hasSize(4);
    }

    @Test
    void aNoticeIsChangedInPlaceAndDeletedOnce() {
        Notice notice = notice("closed", TODAY, TODAY);
        institution.addNotice(notice);

        institution.changeNotice(new Notice(notice.id(), NoticeLevel.WARNING, "it", "open", TODAY, TODAY));
        assertThat(institution.notices()).singleElement().extracting(Notice::english).isEqualTo("open");

        assertThat(institution.deleteNotice(notice.id())).isEmpty();
        assertThat(institution.deleteNotice(notice.id())).isEmpty();
        assertThatThrownBy(() -> institution.changeNotice(notice)).isInstanceOf(NoSuchElementException.class);
    }

    @Test
    void theNoticesHaveALimit() {
        for (int i = 0; i < InstitutionAdministration.MAX_NOTICES; i++) institution.addNotice(notice("n" + i, TODAY, TODAY));

        assertThatThrownBy(() -> institution.addNotice(notice("one more", TODAY, TODAY))).isInstanceOf(StateConflictException.class);
    }

    private static Notice notice(String english, LocalDate start, LocalDate end) {
        return new Notice(UUID.randomUUID(), NoticeLevel.INFO, "it", english, start, end);
    }
}
