package com.alex.unijourneybackend.modules.regulation.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.NoSuchElementException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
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
import com.alex.unijourneybackend.common.domain.time.AcademicYear;
import com.alex.unijourneybackend.modules.regulation.RegulationFixtures;
import com.alex.unijourneybackend.modules.regulation.application.readmodel.RegulationView;
import com.alex.unijourneybackend.modules.regulation.application.readmodel.RegulationView.State;
import com.alex.unijourneybackend.modules.regulation.application.service.RegulationAdministration;
import com.alex.unijourneybackend.modules.regulation.infrastructure.persistence.JdbcRegulationRepository;

/** On a real Postgres without demonstration data, with transactions that commit. Requires Docker. */
@Testcontainers
@DataJpaTest(properties = {
    "spring.cloud.vault.enabled=false",
    "spring.config.on-not-found=ignore",
    "DB_URL=jdbc:postgresql://replaced-by-service-connection/unused",
    "spring.flyway.locations=classpath:db/migration"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({ RegulationAdministration.class, JdbcRegulationRepository.class, RegulationAdministrationIntegrationTest.Config.class })
class RegulationAdministrationIntegrationTest {

    private static final LocalDate TODAY = LocalDate.of(2027, 1, 10);   // 2026/2027

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7-alpine");

    @Autowired private RegulationAdministration regulations;
    @Autowired private JdbcTemplate jdbc;

    @TestConfiguration
    static class Config {
        static Instant now = TODAY.atStartOfDay().toInstant(ZoneOffset.UTC);

        @Bean
        Clock clock() {
            return new Clock() {
                @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
                @Override public Clock withZone(java.time.ZoneId zone) { return this; }
                @Override public Instant instant() { return now; }
            };
        }
    }

    @AfterEach
    void onlyTheFirstOne() {
        jdbc.update("delete from academic.regulations where first_year > 2000");
        Config.now = Config.now.plusSeconds(61);   // what was remembered is forgotten
    }

    @Test
    void theFirstRegulationHasTheRulesTheCodeHad() {
        assertThat(regulations.list()).singleElement().satisfies(view -> {
            assertThat(view.regulation()).isEqualTo(RegulationFixtures.initial());
            assertThat(view.state()).isEqualTo(State.IN_FORCE);
            assertThat(view.canChange()).isFalse();
        });
        assertThat(regulations.inForceOn(TODAY)).isEqualTo(RegulationFixtures.initial());
    }

    @Test
    void aNewOneIsReadAtOnceAndLeavesTheYearsBeforeAsTheyWere() {
        regulations.inForceOn(TODAY);   // remembered

        List<RegulationView> all = regulations.add(RegulationFixtures.another(2027));

        assertThat(all).extracting(RegulationView::state).containsExactly(State.TO_COME, State.IN_FORCE);
        assertThat(regulations.inForceIn(new AcademicYear(2027))).isEqualTo(RegulationFixtures.another(2027));
        assertThat(regulations.inForceIn(new AcademicYear(2026))).isEqualTo(RegulationFixtures.initial());
    }

    @Test
    void whatHasBegunNeverChanges() {
        assertThatThrownBy(() -> regulations.add(RegulationFixtures.another(2026))).isInstanceOf(StateConflictException.class);
        assertThatThrownBy(() -> regulations.change(RegulationFixtures.initial(), 0)).isInstanceOf(StateConflictException.class);
        assertThatThrownBy(() -> regulations.delete(new AcademicYear(2000))).isInstanceOf(StateConflictException.class);
    }

    @Test
    void oneStillToBeginIsChangedOnTopOfTheVersionReadAndMayBeGivenUp() {
        long version = regulations.add(RegulationFixtures.another(2027)).getFirst().version();
        assertThatThrownBy(() -> regulations.add(RegulationFixtures.another(2027))).isInstanceOf(StateConflictException.class);

        assertThat(regulations.change(RegulationFixtures.initialFrom(2027), version).getFirst().regulation()).isEqualTo(RegulationFixtures.initialFrom(2027));
        assertThatThrownBy(() -> regulations.change(RegulationFixtures.another(2027), version)).isInstanceOf(ConcurrentUpdateException.class);
        assertThatThrownBy(() -> regulations.change(RegulationFixtures.another(2030), 0)).isInstanceOf(NoSuchElementException.class);

        assertThat(regulations.delete(new AcademicYear(2027))).hasSize(1);
    }

    /** What another instance writes is read a minute later. */
    @Test
    void whatIsRememberedLastsAMinute() {
        regulations.inForceOn(TODAY);
        jdbc.update("""
            insert into academic.regulations
            select 2027, first_semester_end, second_semester_end, 30, 60, year_cfu_tolerance, bachelor_free_choice_cfu, master_free_choice_cfu,
                bachelor_max_exams, master_max_exams, internship_required, module_validity_years, 0 from academic.regulations
            """);
        AcademicYear next = new AcademicYear(2027);

        assertThat(regulations.inForceIn(next).secondYearEntryCfu()).isEqualTo(18);
        Config.now = Config.now.plusSeconds(60);
        assertThat(regulations.inForceIn(next).secondYearEntryCfu()).isEqualTo(30);
    }

    @Test
    void theDatabaseRefusesWhatTheLawForbids() {
        assertThatThrownBy(() -> jdbc.update("update academic.regulations set bachelor_max_exams = 21")).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("update academic.regulations set master_free_choice_cfu = 7")).isInstanceOf(DataIntegrityViolationException.class);
    }
}
