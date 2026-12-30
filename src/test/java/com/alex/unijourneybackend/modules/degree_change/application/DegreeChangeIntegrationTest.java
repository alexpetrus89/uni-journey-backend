package com.alex.unijourneybackend.modules.degree_change.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.alex.unijourneybackend.common.domain.exception.DomainValidationException;
import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.modules.curriculum.application.service.CurriculumCatalogService;
import com.alex.unijourneybackend.modules.curriculum.infrastructure.persistence.JdbcCurriculumRepository;
import com.alex.unijourneybackend.modules.degree_change.application.port.out.DegreeChangeRepositoryPort;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.DegreeChangeView;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.DestinationView;
import com.alex.unijourneybackend.modules.degree_change.application.service.DegreeChangeService;
import com.alex.unijourneybackend.modules.degree_change.domain.enums.DegreeChangeStatus;
import com.alex.unijourneybackend.modules.degree_change.domain.model.DegreeChangeRequest;
import com.alex.unijourneybackend.modules.degree_change.domain.model.DegreeChangeRequest.Form;
import com.alex.unijourneybackend.modules.degree_change.infrastructure.persistence.JdbcDegreeChangeRepository;
import com.alex.unijourneybackend.modules.degree_change.infrastructure.scheduling.DegreeChangeRetentionScheduler;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.degree_course.infrastructure.persistence.DegreeCoursePersistenceAdapter;
import com.alex.unijourneybackend.modules.degree_course.infrastructure.persistence.DegreeCoursePersistenceMapper;
import com.alex.unijourneybackend.modules.professor_duty.application.api.ProfessorDuties;
import com.alex.unijourneybackend.modules.professor_duty.domain.model.Duty;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.student.infrastructure.persistence.StudentPersistenceAdapter;
import com.alex.unijourneybackend.modules.student.infrastructure.persistence.StudentTypeMapper;
import com.alex.unijourneybackend.modules.student.infrastructure.persistence.StudyPlanPersistenceMapper;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** On a real Postgres with the dev seed; each test is rolled back. Requires Docker. */
@Testcontainers
@DataJpaTest(properties = {
    "spring.cloud.vault.enabled=false",
    "spring.config.on-not-found=ignore",
    "DB_URL=jdbc:postgresql://replaced-by-service-connection/unused",
    "spring.flyway.locations=classpath:db/migration,classpath:db/seed"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({ DegreeChangeService.class, JdbcDegreeChangeRepository.class, StudentPersistenceAdapter.class, StudentTypeMapper.class,
    StudyPlanPersistenceMapper.class, DegreeCoursePersistenceAdapter.class, DegreeCoursePersistenceMapper.class,
    CurriculumCatalogService.class, JdbcCurriculumRepository.class })
class DegreeChangeIntegrationTest {

    /** Luca Moretti (V1012), INGEGNERIA INFORMATICA E DELL'AUTOMAZIONE. */
    private static final UserId LUCA = new UserId(UUID.fromString("77777777-0000-4000-8000-000000000003"));
    private static final String USERNAME = "luca@unijourney.test";
    private static final String STRANGER = "stranger@unijourney.test";
    private static final UserId PROFESSOR = new UserId(UUID.randomUUID());
    private static final byte[] PDF = "%PDF-1.7 transcript".getBytes(StandardCharsets.US_ASCII);

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7-alpine");

    @TestConfiguration
    static class ClockConfig {
        @Bean
        Clock clock() {
            return Clock.systemUTC();
        }
    }

    @Autowired private DegreeChangeService service;
    @Autowired private DegreeChangeRepositoryPort repository;
    @Autowired private JdbcTemplate jdbc;
    @MockitoBean private AccountDirectory accounts;
    @MockitoBean private ProfessorDuties duties;

    private DegreeCourseId gestionale;
    private DegreeCourseId master;

    @BeforeEach
    void people() {
        account(LUCA, USERNAME);
        account(new UserId(UUID.fromString("77777777-0000-4000-8000-000000000004")), STRANGER);
        gestionale = degreeCourse("INGEGNERIA GESTIONALE");
        master = degreeCourse("INGEGNERIA GESTIONALE MAGISTRALE");
        when(duties.professorsOf(any(), any())).thenReturn(List.of());
        when(duties.professorsOf(Duty.DEGREE_CHANGES, gestionale)).thenReturn(List.of(PROFESSOR));
        when(duties.professorsOf(Duty.DEGREE_CHANGES, master)).thenReturn(List.of(PROFESSOR));
        when(duties.professorsOf(Duty.DEGREE_CHANGES, degreeCourse("INGEGNERIA INFORMATICA E DELL'AUTOMAZIONE"))).thenReturn(List.of(PROFESSOR));
    }

    @Test
    void onlyDegreeCoursesOfTheSameLevelWhereSomebodyElseEvaluates() {
        assertThat(service.destinations(USERNAME)).extracting(DestinationView::name).containsExactly("INGEGNERIA GESTIONALE");
        assertThatThrownBy(() -> service.draft(USERNAME, form(master, null))).isInstanceOf(StateConflictException.class);

        when(duties.professorsOf(Duty.DEGREE_CHANGES, gestionale)).thenReturn(List.of(LUCA));
        assertThat(service.destinations(USERNAME)).as("nobody evaluates their own request").isEmpty();
    }

    @Test
    void theCurriculumIsChosenWhereThereAreCurricula() {
        assertThatThrownBy(() -> service.draft(USERNAME, form(gestionale, null))).isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(() -> service.draft(USERNAME, form(gestionale, "Alchimia"))).isInstanceOf(NoSuchElementException.class);
    }

    @Test
    void fromTheDraftToTheWithdrawal() {
        assertThat(service.mine(USERNAME).mayAsk()).isTrue();
        UUID id = draft();
        assertThat(service.mine(USERNAME).mayAsk()).as("one open request at a time").isFalse();

        service.edit(USERNAME, id, new Form(gestionale, "Industriale", "I changed my mind", "See the attachment"));
        DegreeChangeView.File file = service.attach(USERNAME, id, "transcript.pdf", PDF).attachments().getFirst();
        assertThat(service.download(USERNAME, id, file.id())).satisfies(found -> {
            assertThat(found.content()).isEqualTo(PDF);
            assertThat(found.mediaType()).isEqualTo("application/pdf");
        });
        service.submit(USERNAME, id);
        assertThatThrownBy(() -> service.delete(USERNAME, id)).isInstanceOf(StateConflictException.class);
        service.withdraw(USERNAME, id);

        assertThat(service.mine(USERNAME)).satisfies(mine -> {
            assertThat(mine.mayAsk()).isTrue();
            assertThat(mine.requests()).singleElement().satisfies(view -> {
                assertThat(view.status()).isEqualTo(DegreeChangeStatus.WITHDRAWN);
                assertThat(view.register()).isEqualTo("100003");
                assertThat(view.from()).isEqualTo("INGEGNERIA INFORMATICA E DELL'AUTOMAZIONE");
                assertThat(view.destination()).isEqualTo("INGEGNERIA GESTIONALE");
                assertThat(view.motivation()).isEqualTo("I changed my mind");
                assertThat(view.closedAt()).isNotNull();
                assertThat(view.attachments()).hasSize(1);
            });
        });
        assertThat(service.ofAccount(LUCA)).singleElement()
            .satisfies(entry -> assertThat(entry.attachments()).containsExactly("transcript.pdf"));
    }

    @Test
    void somebodyElsesRequestDoesNotExist() {
        UUID id = draft();
        UUID file = service.attach(USERNAME, id, "transcript.pdf", PDF).attachments().getFirst().id();
        Form form = form(gestionale, "Industriale");

        assertThat(service.mine(STRANGER).requests()).isEmpty();
        assertThatThrownBy(() -> service.download(STRANGER, id, file)).isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> service.edit(STRANGER, id, form)).isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> service.attach(STRANGER, id, "a.pdf", PDF)).isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> service.detach(STRANGER, id, file)).isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> service.submit(STRANGER, id)).isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> service.withdraw(STRANGER, id)).isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> service.delete(STRANGER, id)).isInstanceOf(NoSuchElementException.class);
    }

    @Test
    void aDestinationWithoutAProfessorAnyMoreIsNotSubmitted() {
        UUID id = draft();
        when(duties.professorsOf(Duty.DEGREE_CHANGES, gestionale)).thenReturn(List.of());
        assertThatThrownBy(() -> service.submit(USERNAME, id)).isInstanceOf(StateConflictException.class);
    }

    @Test
    void aDraftIsDeletedWithItsFiles() {
        UUID id = draft();
        UUID file = service.attach(USERNAME, id, "a.pdf", PDF).attachments().getFirst().id();
        service.attach(USERNAME, id, "b.pdf", PDF);
        assertThat(service.detach(USERNAME, id, file).attachments()).extracting(DegreeChangeView.File::fileName).containsExactly("b.pdf");

        service.delete(USERNAME, id);
        assertThat(count("degree_change_requests")).isZero();
        assertThat(count("degree_change_attachments")).isZero();
    }

    /** What two requests at the same moment meet. */
    @Test
    void theDatabaseKeepsOneOpenRequestForEachAccount() {
        draft();
        DegreeChangeRequest second = DegreeChangeRequest.draft(LUCA, new Register("100003"), master, form(gestionale, null), Clock.systemUTC().instant());
        assertThatThrownBy(() -> repository.create(second)).isInstanceOf(StateConflictException.class);
    }

    @Test
    void theDatabaseRefusesASubmittedRequestWithoutADate() {
        draft();
        assertThatThrownBy(() -> jdbc.update("update academic.degree_change_requests set status = 'SUBMITTED'"))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void afterAYearTheFilesOfAClosedRequestAreGone() {
        UUID id = draft();
        service.attach(USERNAME, id, "transcript.pdf", PDF);
        service.submit(USERNAME, id);
        service.withdraw(USERNAME, id);
        UUID forgotten = draft();
        DegreeChangeRetentionScheduler scheduler = new DegreeChangeRetentionScheduler(repository, Duration.ofDays(365), Clock.systemUTC());

        scheduler.purge();
        assertThat(count("degree_change_attachments")).isEqualTo(1);
        assertThat(count("degree_change_requests")).isEqualTo(2);

        jdbc.update("update academic.degree_change_requests set closed_at = now() - interval '366 days' where id = ?", id);
        jdbc.update("update academic.degree_change_requests set updated_at = now() - interval '366 days' where id = ?", forgotten);
        scheduler.purge();
        assertThat(count("degree_change_attachments")).isZero();
        assertThat(service.mine(USERNAME).requests()).extracting(DegreeChangeView::id).containsExactly(id);
    }

    private UUID draft() {
        return service.draft(USERNAME, form(gestionale, "Industriale")).id();
    }

    private static Form form(DegreeCourseId destination, String curriculum) {
        return new Form(destination, curriculum, "Because", null);
    }

    private int count(String table) {
        return jdbc.queryForObject("select count(*) from academic." + table, Integer.class);
    }

    private DegreeCourseId degreeCourse(String name) {
        return new DegreeCourseId(jdbc.queryForObject("select id from academic.degree_courses where name = ?", UUID.class, name));
    }

    private void account(UserId id, String username) {
        AccountSummary account = new AccountSummary(id, username, "Name", "Surname", LocalDate.of(2004, 1, 1), 22, "X", null,
            "Via Roma 1", "Bari", "Italia", "70100", Set.of(RoleType.STUDENT));
        when(accounts.findByUsername(username)).thenReturn(Optional.of(account));
        when(accounts.requireByUsername(username)).thenReturn(account);
    }
}
