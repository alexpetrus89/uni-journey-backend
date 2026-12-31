package com.alex.unijourneybackend.modules.professor_duty.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.alex.unijourneybackend.common.domain.exception.ErrorCode;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.degree_course.infrastructure.persistence.DegreeCoursePersistenceAdapter;
import com.alex.unijourneybackend.modules.degree_course.infrastructure.persistence.DegreeCoursePersistenceMapper;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.professor.infrastructure.persistence.ProfessorPersistenceAdapter;
import com.alex.unijourneybackend.modules.professor.infrastructure.persistence.ProfessorTypeMapper;
import com.alex.unijourneybackend.modules.professor_duty.application.readmodel.DutyView;
import com.alex.unijourneybackend.modules.professor_duty.application.readmodel.DutyView.Holder;
import com.alex.unijourneybackend.modules.professor_duty.application.service.ProfessorDutyService;
import com.alex.unijourneybackend.modules.professor_duty.domain.exception.DutyNotEntrustedException;
import com.alex.unijourneybackend.modules.professor_duty.domain.model.Duty;
import com.alex.unijourneybackend.modules.professor_duty.infrastructure.persistence.JdbcProfessorDutyRepository;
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
@Import({ ProfessorDutyService.class, JdbcProfessorDutyRepository.class, ProfessorPersistenceAdapter.class, ProfessorTypeMapper.class,
    DegreeCoursePersistenceAdapter.class, DegreeCoursePersistenceMapper.class })
class ProfessorDutyIntegrationTest {

    private static final String DEGREE = "INGEGNERIA GESTIONALE";
    private static final String USERNAME = "professor@unijourney.test";
    private static final ProfessorCode PROFESSOR = new ProfessorCode("GF31KL07");

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7-alpine");

    @Autowired private ProfessorDutyService duties;
    @MockitoBean private AccountDirectory accounts;
    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void onlyThisProfessor() {
        jdbc.update("delete from people.professor_duties");   // the seed entrusts some
        AccountSummary account = new AccountSummary(professorId(), USERNAME, "Ada", "Neri", LocalDate.of(1970, 1, 1), 56, "X", null,
            "Via Roma 1", "Bari", "Italia", "70100", Set.of(RoleType.PROFESSOR));
        when(accounts.findByUsername(USERNAME)).thenReturn(Optional.of(account));
        when(accounts.findAllById(any())).thenReturn(Map.of(account.id(), account));
    }

    /** The rows of a later version stay when this one comes back. */
    @Test
    void aDutyOfALaterVersionIsLeftOut() {
        DegreeCourseId degreeCourse = new DegreeCourseId(jdbc.queryForObject("select id from academic.degree_courses where name = ?", UUID.class, DEGREE));
        duties.entrust(degreeCourse, Duty.CURRICULA, PROFESSOR);
        jdbc.execute("alter table people.professor_duties drop constraint ck_professor_duties_duty");
        jdbc.update("insert into people.professor_duties select degree_course_id, 'SOMETHING_NEW', professor_id from people.professor_duties");

        assertThat(duties.ofProfessor(USERNAME)).singleElement().satisfies(held -> assertThat(held.duty()).isEqualTo(Duty.CURRICULA));
        assertThat(duties.ofDegreeCourse(DEGREE)).hasSize(Duty.values().length);
    }

    @Test
    void aDutyHoldsForItsDegreeCourseOnly() {
        DegreeCourseId degree = degreeCourse(DEGREE);
        DegreeCourseId other = degreeCourse("INGEGNERIA GESTIONALE MAGISTRALE");

        duties.entrust(degree, Duty.CURRICULA, PROFESSOR);
        List<DutyView> all = duties.entrust(degree, Duty.CURRICULA, PROFESSOR);   // safe to repeat

        assertThat(all).extracting(DutyView::duty).containsExactly(Duty.values());
        assertThat(holders(all, Duty.CURRICULA)).containsExactly(PROFESSOR.value());
        assertThat(holders(all, Duty.DEGREE_CHANGES)).isEmpty();
        assertThat(duties.isEntrusted(USERNAME, Duty.CURRICULA, degree)).isTrue();
        assertThat(duties.isEntrusted(USERNAME, Duty.DEGREE_CHANGES, degree)).isFalse();
        assertThat(duties.isEntrusted(USERNAME, Duty.CURRICULA, other)).isFalse();
        assertThat(duties.isEntrusted("nobody@unijourney.test", Duty.CURRICULA, degree)).isFalse();
        assertThat(duties.degreeCoursesOf(USERNAME, Duty.CURRICULA)).containsExactly(degree);
        assertThat(duties.professorsOf(Duty.CURRICULA, degree)).containsExactly(professorId());
        assertThat(duties.ofProfessor(USERNAME)).singleElement()
            .satisfies(mine -> assertThat(mine.degreeCourse()).isEqualTo(DEGREE));
        assertThatThrownBy(() -> duties.require(USERNAME, Duty.CURRICULA, other))
            .isInstanceOfSatisfying(DutyNotEntrustedException.class, e -> assertThat(e.getCode()).isEqualTo(ErrorCode.ACCESS_DENIED));
    }

    @Test
    void withdrawnItStopsAtOnce() {
        DegreeCourseId degree = degreeCourse(DEGREE);
        duties.entrust(degree, Duty.CURRICULA, PROFESSOR);

        assertThat(holders(duties.withdraw(degree, Duty.CURRICULA, PROFESSOR), Duty.CURRICULA)).isEmpty();
        assertThat(duties.isEntrusted(USERNAME, Duty.CURRICULA, degree)).isFalse();
        duties.withdraw(degree, Duty.CURRICULA, PROFESSOR);
    }

    @Test
    void aRemovedProfessorHoldsNothing() {
        DegreeCourseId degree = degreeCourse(DEGREE);
        duties.entrust(degree, Duty.DEGREE_CHANGES, PROFESSOR);

        jdbc.update("update people.professors set deleted = true where professor_code = ?", PROFESSOR.value());

        assertThat(duties.isEntrusted(USERNAME, Duty.DEGREE_CHANGES, degree)).isFalse();
        assertThat(duties.professorsOf(Duty.DEGREE_CHANGES, degree)).isEmpty();
        assertThat(duties.degreeCoursesOf(USERNAME, Duty.DEGREE_CHANGES)).isEmpty();
    }

    @Test
    void aRevivedProfileStartsWithoutDuties() {
        DegreeCourseId degree = degreeCourse(DEGREE);
        duties.entrust(degree, Duty.DEGREE_CHANGES, PROFESSOR);

        duties.professorRemoved(professorId());   // the profile itself is never removed here: as good as revived

        assertThat(duties.isEntrusted(USERNAME, Duty.DEGREE_CHANGES, degree)).isFalse();
    }

    @Test
    void unknownNamesAreNotFoundAndTheDatabaseRefusesOtherDuties() {
        DegreeCourseId degree = degreeCourse(DEGREE);

        assertThatThrownBy(() -> duties.ofDegreeCourse("ALCHIMIA")).isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> duties.entrust(DegreeCourseId.newId(), Duty.CURRICULA, PROFESSOR)).isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> duties.entrust(degree, Duty.CURRICULA, new ProfessorCode("ZZZZZZZZ"))).isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> jdbc.update("insert into people.professor_duties values (?, 'COFFEE', ?)", degree.id(), professorId().id()))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    private static List<String> holders(List<DutyView> all, Duty duty) {
        return all.stream().filter(view -> view.duty() == duty).flatMap(view -> view.professors().stream()).map(Holder::professorCode).toList();
    }

    private UserId professorId() {
        return new UserId(jdbc.queryForObject("select id from people.professors where professor_code = ?", UUID.class, PROFESSOR.value()));
    }

    private DegreeCourseId degreeCourse(String name) {
        return new DegreeCourseId(jdbc.queryForObject("select id from academic.degree_courses where name = ?", UUID.class, name));
    }
}
