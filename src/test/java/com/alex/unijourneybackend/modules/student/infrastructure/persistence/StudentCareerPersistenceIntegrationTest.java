package com.alex.unijourneybackend.modules.student.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.student.domain.enums.CareerStatus;
import com.alex.unijourneybackend.modules.student.domain.model.StudyPlan;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.valueobject.CareerId;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Graduation;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

import jakarta.persistence.EntityManager;

/**
 * Careers on a real Postgres with the dev seed (V20 constraints and indexes): a seeded student
 * graduates and enrolls in a master. Requires Docker.
 */
@Testcontainers
@DataJpaTest(properties = {
    "spring.cloud.vault.enabled=false",
    // application.properties imports Vault as mandatory config data: ignore it when Vault is off
    "spring.config.on-not-found=ignore",
    "DB_URL=jdbc:postgresql://replaced-by-service-connection/unused",
    "spring.flyway.locations=classpath:db/migration,classpath:db/seed"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class StudentCareerPersistenceIntegrationTest {

    /** Luca Moretti (V1012), INGEGNERIA INFORMATICA. */
    private static final UserId LUCA = new UserId(UUID.fromString("77777777-0000-4000-8000-000000000003"));

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7-alpine");

    @TestConfiguration
    static class AdapterConfig {
        @Bean
        StudentPersistenceAdapter studentPersistenceAdapter(StudentJpaRepository repository) {
            return new StudentPersistenceAdapter(repository, new StudentTypeMapper(new StudyPlanPersistenceMapper()), mock(AccountDirectory.class));
        }
    }

    @Autowired
    private StudentPersistenceAdapter adapter;

    @Autowired
    private EntityManager em;

    @Autowired
    private PlatformTransactionManager transactions;

    @Autowired
    private JdbcTemplate jdbc;

    /** Two real transactions: who books keeps the career open, who closes it waits, and who comes after finds it closed. */
    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void aCareerIsNotClosedUnderABookingNorBookedWhileItCloses() throws Exception {
        Register register = new Register("100003");
        TransactionTemplate transaction = new TransactionTemplate(transactions);
        CountDownLatch closing = new CountDownLatch(1);
        try (ExecutorService other = Executors.newSingleThreadExecutor()) {
            Future<?> booking = transaction.execute(status -> {
                adapter.lockForClosing(register);
                jdbc.update("update people.students set status = 'TRANSFERRED', transferred_on = current_date where register = '100003'");
                Future<?> late = other.submit(() -> transaction.executeWithoutResult(inner -> {
                    closing.countDown();
                    adapter.requireOpen(register);
                }));
                await(closing);
                assertThatThrownBy(() -> late.get(500, TimeUnit.MILLISECONDS)).as("waits").isInstanceOf(TimeoutException.class);
                return late;
            });
            assertThatThrownBy(() -> booking.get(10, TimeUnit.SECONDS)).cause().isInstanceOf(StateConflictException.class);
        } finally {
            jdbc.update("update people.students set status = 'ACTIVE', transferred_on = null where register = '100003'");
        }
        transaction.executeWithoutResult(status -> adapter.requireOpen(register));
    }

    private static void await(CountDownLatch latch) {
        try {
            assertThat(latch.await(10, TimeUnit.SECONDS)).isTrue();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(interrupted);
        }
    }

    @Test
    void existingStudentsAreOneActiveCurrentCareerKeyedByTheirAccount() {
        Student luca = adapter.findById(LUCA).orElseThrow();

        assertThat(luca.getCareerId().id()).isEqualTo(LUCA.id());
        assertThat(luca.getStatus()).isEqualTo(CareerStatus.ACTIVE);
        assertThat(luca.getRegister()).isEqualTo(new Register("100003"));
        assertThat(adapter.findCareers(LUCA)).containsExactly(luca);
    }

    @Test
    void aGraduateEnrollsInAMasterThatBecomesTheCurrentCareer() {
        Student bachelor = adapter.findById(LUCA).orElseThrow();
        bachelor.graduate(new Graduation(LocalDate.now(), 110, true), bachelor.getStudyPlan().getCourseIds());
        adapter.save(bachelor);

        UUID master = (UUID) em.createNativeQuery("select id from academic.degree_courses where name = 'INGEGNERIA INFORMATICA MAGISTRALE'").getSingleResult();
        Student career = new Student(LUCA, new Register("199001"), new DegreeCourseId(master),
            new StudyPlan("ORD270", Set.of(new CourseId(firstCourseOf(master)))), LocalDate.now());
        adapter.create(career);
        em.clear();

        Student current = adapter.findById(LUCA).orElseThrow();
        assertThat(current.getCareerId()).isEqualTo(career.getCareerId());
        assertThat(current.getRegister()).isEqualTo(new Register("199001"));
        assertThat(current.isActive()).isTrue();

        List<Student> careers = adapter.findCareers(LUCA);
        assertThat(careers).hasSize(2);
        Student closed = careers.stream().filter(c -> !c.isActive()).findFirst().orElseThrow();
        assertThat(closed.getRegister()).isEqualTo(new Register("100003"));
        assertThat(closed.getGraduation()).contains(new Graduation(LocalDate.now(), 110, true));
        // the admin list still has one row per student
        assertThat(adapter.findAll(com.alex.unijourneybackend.common.domain.pagination.PageQuery.unpaged()).content())
            .filteredOn(s -> s.getId().equals(LUCA)).hasSize(1);
    }

    @Test
    void aCareerClosedByAChangeOfDegreeCourseAndTheOneThatStartsFromTheSecondYear() {
        CourseId course = new CourseId(firstCourseOf(adapter.findById(LUCA).orElseThrow().getDegreeCourseId().id()));
        em.createNativeQuery("update people.students set status = 'TRANSFERRED', transferred_on = :day where account_id = :account")
            .setParameter("day", LocalDate.now()).setParameter("account", LUCA.id()).executeUpdate();
        em.clear();
        Student left = adapter.findById(LUCA).orElseThrow();
        assertThat(left.getStatus()).isEqualTo(CareerStatus.TRANSFERRED);
        assertThat(left.getTransferredOn()).contains(LocalDate.now());

        Student next = Student.restore(CareerId.newId(), LUCA, new Register("199002"), left.getDegreeCourseId(),
            new StudyPlan("ORD270", Set.of(course)), LocalDate.now(), 2, CareerStatus.ACTIVE, null, null);
        adapter.create(next);
        em.clear();

        assertThat(adapter.findById(LUCA).orElseThrow().getEntryYear()).isEqualTo(2);
        assertThat(adapter.findActiveByStudyPlanCourse(course))
            .filteredOn(planned -> planned.accountId().equals(LUCA)).singleElement()
            .extracting(planned -> planned.yearsCountedFrom()).isEqualTo(LocalDate.now().minusYears(1));
    }

    private UUID firstCourseOf(UUID degreeCourse) {
        return (UUID) em.createNativeQuery("select id from academic.courses where degree_course_id = :dc order by name limit 1")
            .setParameter("dc", degreeCourse).getSingleResult();
    }
}
