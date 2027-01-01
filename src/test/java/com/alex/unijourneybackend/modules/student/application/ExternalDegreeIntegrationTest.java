package com.alex.unijourneybackend.modules.student.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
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

import com.alex.unijourneybackend.common.application.port.out.EmailMessage;
import com.alex.unijourneybackend.common.application.port.out.EmailSenderPort;
import com.alex.unijourneybackend.common.domain.exception.ConcurrentUpdateException;
import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.modules.course.infrastructure.persistence.CoursePersistenceAdapter;
import com.alex.unijourneybackend.modules.course.infrastructure.persistence.CoursePersistenceMapper;
import com.alex.unijourneybackend.modules.curriculum.application.service.CurriculumCatalogService;
import com.alex.unijourneybackend.modules.curriculum.infrastructure.persistence.JdbcCurriculumRepository;
import com.alex.unijourneybackend.modules.degree_course.domain.enums.DegreeType;
import com.alex.unijourneybackend.modules.degree_course.infrastructure.persistence.DegreeCoursePersistenceAdapter;
import com.alex.unijourneybackend.modules.degree_course.infrastructure.persistence.DegreeCoursePersistenceMapper;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorRepositoryPort;
import com.alex.unijourneybackend.modules.student.application.factory.StudentFactory;
import com.alex.unijourneybackend.modules.student.application.port.out.EnrollmentPort;
import com.alex.unijourneybackend.modules.student.application.port.out.PassedCoursesPort;
import com.alex.unijourneybackend.modules.student.application.readmodel.CareerViewAssembler;
import com.alex.unijourneybackend.modules.student.application.readmodel.DeclaredDegreeView;
import com.alex.unijourneybackend.modules.student.application.readmodel.MyExternalDegree;
import com.alex.unijourneybackend.modules.student.application.service.DegreeDeclarations;
import com.alex.unijourneybackend.modules.student.application.service.StudentProfileService;
import com.alex.unijourneybackend.modules.student.domain.enums.DeclarationStatus;
import com.alex.unijourneybackend.modules.student.domain.exception.ExternalDegreeNotVerifiedException;
import com.alex.unijourneybackend.modules.student.domain.exception.ExternalDegreeRequiredException;
import com.alex.unijourneybackend.modules.student.domain.service.RegisterGenerator;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.student.infrastructure.persistence.JdbcDegreeDeclarationRepository;
import com.alex.unijourneybackend.modules.student.infrastructure.persistence.StudentPersistenceAdapter;
import com.alex.unijourneybackend.modules.student.infrastructure.persistence.StudentTypeMapper;
import com.alex.unijourneybackend.modules.student.infrastructure.persistence.StudyPlanPersistenceMapper;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.application.api.AccountManagement;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.ExternalDegree;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

import jakarta.persistence.EntityManager;

/** Entering a master's degree course with a bachelor's degree of another university, on a real Postgres. Requires Docker. */
@Testcontainers
@DataJpaTest(properties = {
    "spring.cloud.vault.enabled=false",
    "spring.config.on-not-found=ignore",
    "DB_URL=jdbc:postgresql://replaced-by-service-connection/unused",
    "app.frontend.base-url=https://uni.example",
    "spring.flyway.locations=classpath:db/migration,classpath:db/seed"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({ DegreeDeclarations.class, JdbcDegreeDeclarationRepository.class, StudentProfileService.class, StudentFactory.class,
    StudentPersistenceAdapter.class, StudentTypeMapper.class, StudyPlanPersistenceMapper.class, CareerViewAssembler.class,
    CurriculumCatalogService.class, JdbcCurriculumRepository.class, CoursePersistenceAdapter.class, CoursePersistenceMapper.class,
    DegreeCoursePersistenceAdapter.class, DegreeCoursePersistenceMapper.class })
class ExternalDegreeIntegrationTest {

    private static final String MASTER = "INGEGNERIA INFORMATICA MAGISTRALE";
    private static final String BACHELOR = "INGEGNERIA INFORMATICA E DELL'AUTOMAZIONE";
    /** An account that is not a student (V1018). */
    private static final UserId NEWCOMER = new UserId(UUID.fromString("adadadad-0000-4000-8000-000000000001"));
    private static final String USERNAME = "newcomer@unijourney.test";
    /** Sanne de Vries (V1029), enrolled in the master with a declaration still to verify. */
    private static final UserId SANNE = new UserId(UUID.fromString("77777777-0000-4000-8000-000000000020"));
    private static final ExternalDegree LYON = new ExternalDegree("Université de Lyon", "Licence informatique", "FR", LocalDate.of(2026, 7, 1), "14/20");

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7-alpine");

    @TestConfiguration
    static class Config {
        @Bean
        Clock clock() { return Clock.systemDefaultZone(); }
    }

    @MockitoBean private EmailSenderPort email;
    @MockitoBean private EnrollmentPort enrollments;
    @MockitoBean private AccountDirectory accounts;
    @MockitoBean private AccountManagement accountManagement;
    @MockitoBean private ProfessorRepositoryPort professors;
    @MockitoBean private RegisterGenerator registers;
    @MockitoBean private PassedCoursesPort passedCourses;

    @Autowired private StudentProfileService profiles;
    @Autowired private DegreeDeclarations declarations;
    @Autowired private StudentPersistenceAdapter students;
    @Autowired private DegreeCoursePersistenceAdapter degreeCourses;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private EntityManager entityManager;

    @BeforeEach
    void setUp() {
        AccountSummary newcomer = summary(NEWCOMER, USERNAME);
        AccountSummary sanne = summary(SANNE, "sanne.devries@unijourney.test");
        when(accounts.requireByUsername(USERNAME)).thenReturn(newcomer);
        when(accounts.requireById(NEWCOMER)).thenReturn(newcomer);
        when(accounts.findAllById(anyCollection())).thenReturn(Map.of(NEWCOMER, newcomer, SANNE, sanne));
        when(accountManagement.grantRole(any(), any())).thenReturn(mock(User.class));
        when(registers.generate()).thenReturn(new Register("199003"), new Register("199004"));
        when(passedCourses.passedCourseIds(any())).thenReturn(Set.of());
    }

    @Test
    void aMasterAsksForABachelorsDegreeAndABachelorDoesNot() {
        assertThatThrownBy(() -> profiles.requireEntry(MASTER, null)).isInstanceOf(ExternalDegreeRequiredException.class);
        assertThatCode(() -> profiles.requireEntry(MASTER, LYON)).doesNotThrowAnyException();
        assertThatCode(() -> profiles.requireEntry(BACHELOR, null)).doesNotThrowAnyException();
        assertThatThrownBy(() -> profiles.addProfile(NEWCOMER, MASTER, null, "ORD270", null)).isInstanceOf(ExternalDegreeRequiredException.class);

        profiles.addProfile(NEWCOMER, BACHELOR, null, "ORD270", LYON);

        assertThat(declarations.declaredBy(NEWCOMER)).as("asked for nothing, kept nothing").isEmpty();
        assertThat(declarations.isConditional(NEWCOMER)).isFalse();
    }

    @Test
    void theEnrollmentIsConditionalUntilTheAdministrationVerifies() {
        enrollInMaster();
        assertThat(declarations.isConditional(NEWCOMER)).isTrue();
        assertThat(declarations.all()).contains(NEWCOMER, SANNE);
        assertThatThrownBy(() -> declarations.requireVerified(NEWCOMER)).isInstanceOf(ExternalDegreeNotVerifiedException.class);

        DeclaredDegreeView rejected = declarations.reject(NEWCOMER.id(), 0, "The university does not know it");
        assertThat(rejected.degree().status()).isEqualTo(DeclarationStatus.REJECTED);
        assertThat(declarations.isConditional(NEWCOMER)).as("rejected").isTrue();
        assertThat(declarations.mine(USERNAME).neededForMaster()).isTrue();

        MyExternalDegree corrected = declarations.correct(USERNAME, new ExternalDegree("Université Lyon 1", "Licence", "FR", LocalDate.of(2026, 7, 2), null));
        assertThat(corrected.declaration().status()).isEqualTo(DeclarationStatus.DECLARED);
        assertThat(corrected.declaration().reasons()).isNull();
        assertThat(corrected.neededForMaster()).isFalse();

        // who decides on the page opened before the correction is told, instead of verifying what they have not read
        assertThatThrownBy(() -> declarations.verify(NEWCOMER.id(), 1)).isInstanceOf(ConcurrentUpdateException.class);
        declarations.verify(NEWCOMER.id(), corrected.declaration().version());

        assertThat(declarations.all()).doesNotContain(NEWCOMER);
        assertThatCode(() -> declarations.requireVerified(NEWCOMER)).doesNotThrowAnyException();
        assertThatThrownBy(() -> declarations.correct(USERNAME, LYON)).isInstanceOf(StateConflictException.class);

        ArgumentCaptor<EmailMessage> sent = ArgumentCaptor.forClass(EmailMessage.class);
        verify(email, org.mockito.Mockito.times(2)).send(sent.capture());
        assertThat(sent.getAllValues()).extracting(message -> message.model().get("verified")).containsExactly(false, true);
    }

    @Test
    void theAdministrationSeesFirstWhoWaits() {
        enrollInMaster();
        declarations.verify(NEWCOMER.id(), 0);

        var page = declarations.all(new PageQuery(0, 10));

        assertThat(page.totalElements()).isEqualTo(2);
        assertThat(page.content()).extracting(view -> view.studentId()).containsExactly(SANNE.id(), NEWCOMER.id());
    }

    @Test
    void aVerifiedDegreeAlsoOpensASecondMaster() {
        enrollInMaster();
        declarations.verify(NEWCOMER.id(), 0);
        jdbc.update("update people.students set status = 'GRADUATED', graduated_on = current_date, final_grade = 110 where account_id = ?", NEWCOMER.id());
        entityManager.clear();

        profiles.enrollInNewCareer(NEWCOMER, "INGEGNERIA GESTIONALE MAGISTRALE", null, "ORD270", null);
        entityManager.flush();

        assertThat(declarations.isConditional(NEWCOMER)).isFalse();
    }

    @Test
    void aFiveYearDegreeCourseNeedsNoDegreeAndOpensAMaster() {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into academic.degree_courses (id, duration, graduation_class, name) values (?, 5, 'SINGLE_CYCLE', 'ARCHITETTURA')", id);
        assertThat(degreeCourses.findByName("ARCHITETTURA")).hasValueSatisfying(
            course -> assertThat(course.getGraduationClass()).isEqualTo(DegreeType.SINGLE_CYCLE));

        profiles.addProfile(NEWCOMER, "ARCHITETTURA", null, "ORD270", null);
        entityManager.flush();
        jdbc.update("update people.students set status = 'GRADUATED', graduated_on = current_date, final_grade = 100 where account_id = ?", NEWCOMER.id());
        entityManager.clear();
        assertThat(declarations.mine(USERNAME).neededForMaster()).isFalse();
        profiles.enrollInNewCareer(NEWCOMER, MASTER, null, "ORD270", null);
        entityManager.flush();

        assertThat(declarations.isConditional(NEWCOMER)).isFalse();
        verifyNoInteractions(email);
    }

    @Test
    void theDatabaseRefusesAnAnswerWithoutItsDay() {
        assertThatThrownBy(() -> jdbc.update("update people.external_degrees set status = 'VERIFIED'"))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    private void enrollInMaster() {
        profiles.addProfile(NEWCOMER, MASTER, null, "ORD270", LYON);
        entityManager.flush();
        entityManager.clear();
    }

    private static AccountSummary summary(UserId id, String username) {
        return new AccountSummary(id, username, "New", "Comer", LocalDate.of(2003, 1, 1), 23, null, null, null, null, null, null, Set.of());
    }
}
