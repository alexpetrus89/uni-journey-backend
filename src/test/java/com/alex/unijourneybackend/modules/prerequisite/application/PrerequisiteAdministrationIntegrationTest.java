package com.alex.unijourneybackend.modules.prerequisite.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.course.infrastructure.persistence.CoursePersistenceAdapter;
import com.alex.unijourneybackend.modules.course.infrastructure.persistence.CoursePersistenceMapper;
import com.alex.unijourneybackend.modules.degree_course.infrastructure.persistence.DegreeCoursePersistenceAdapter;
import com.alex.unijourneybackend.modules.degree_course.infrastructure.persistence.DegreeCoursePersistenceMapper;
import com.alex.unijourneybackend.modules.prerequisite.application.readmodel.CoursePrerequisitesView;
import com.alex.unijourneybackend.modules.prerequisite.application.readmodel.CoursePrerequisitesView.Item;
import com.alex.unijourneybackend.modules.prerequisite.application.service.PrerequisiteAdministration;
import com.alex.unijourneybackend.modules.prerequisite.domain.exception.PrerequisiteNotAllowedException;
import com.alex.unijourneybackend.modules.prerequisite.infrastructure.persistence.JdbcPrerequisiteRepository;

/** On a real Postgres with the dev seed, with transactions that commit. Requires Docker. */
@Testcontainers
@DataJpaTest(properties = {
    "spring.cloud.vault.enabled=false",
    "spring.config.on-not-found=ignore",
    "DB_URL=jdbc:postgresql://replaced-by-service-connection/unused",
    "spring.flyway.locations=classpath:db/migration,classpath:db/seed"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({ PrerequisiteAdministration.class, JdbcPrerequisiteRepository.class, CoursePersistenceAdapter.class, CoursePersistenceMapper.class,
    DegreeCoursePersistenceAdapter.class, DegreeCoursePersistenceMapper.class })
class PrerequisiteAdministrationIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7-alpine");

    @Autowired private PrerequisiteAdministration prerequisites;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PlatformTransactionManager transactions;

    @Test
    void theSeededPrerequisitesRespectTheRules() {
        List<CoursePrerequisitesView> courses = prerequisites.ofDegreeCourse("INGEGNERIA GESTIONALE");

        assertThat(courses.stream().mapToInt(course -> course.prerequisites().size()).sum()).isEqualTo(17);
        assertThat(courses).allSatisfy(course -> assertThat(course.prerequisites()).allSatisfy(before ->
            assertThat(before.yearOfStudy() * 10 + before.semester()).isLessThanOrEqualTo(course.yearOfStudy() * 10 + course.semester())));
        assertThat(jdbc.queryForObject("""
            with recursive path (start, node) as (
                select course_id, prerequisite_id from academic.course_prerequisites
                union select p.start, e.prerequisite_id from path p join academic.course_prerequisites e on e.course_id = p.node)
            select count(*) from path where start = node""", Integer.class)).as("courses in a cycle").isZero();
    }

    @Test
    void addAndRemoveAreSafeToRepeat() {
        CourseId course = course("INGEGNERIA INFORMATICA E DELL'AUTOMAZIONE", "calcolo numerico");
        CourseId before = course("INGEGNERIA INFORMATICA E DELL'AUTOMAZIONE", "analisi matematica");

        prerequisites.add(course, before);
        assertThat(names(prerequisites.add(course, before), course)).containsExactly("analisi matematica");
        prerequisites.remove(course, before);
        assertThat(names(prerequisites.remove(course, before), course)).isEmpty();
    }

    /**
     * Two administrators, two opposite prerequisites, neither sees the other's yet. Without the lock both would be
     * accepted and close a cycle.
     */
    @Test
    void oppositePrerequisitesAtTheSameMomentAreNotBothAccepted() {
        String degree = "INGEGNERIA INFORMATICA E DELL'AUTOMAZIONE";
        CourseId one = course(degree, "geometria e algebra");
        CourseId other = course(degree, "analisi matematica");
        jdbc.update("update academic.course_modules set semester = 1 where course_id = ?", other.id());   // same period, both ways possible
        jdbc.update("update academic.courses set semester = 1 where id in (?, ?)", one.id(), other.id());

        CompletableFuture<Void> second = new TransactionTemplate(transactions).execute(status -> {
            prerequisites.add(one, other);
            CompletableFuture<Void> waiting = CompletableFuture.runAsync(() -> prerequisites.add(other, one));
            assertThat(waiting).as("waits for this transaction").isNotCompleted();
            assertThatThrownBy(() -> waiting.get(Duration.ofMillis(500).toMillis(), TimeUnit.MILLISECONDS))
                .isInstanceOf(java.util.concurrent.TimeoutException.class);
            return waiting;
        });

        assertThatThrownBy(second::join).isInstanceOf(CompletionException.class).hasCauseInstanceOf(PrerequisiteNotAllowedException.class);
        prerequisites.remove(one, other);
    }

    @Test
    void theDatabaseRefusesACourseOfAnotherDegreeCourse() {
        CourseId course = course("INGEGNERIA GESTIONALE", "analisi matematica");
        CourseId stranger = course("INGEGNERIA INFORMATICA E DELL'AUTOMAZIONE", "chimica");

        assertThatThrownBy(() -> jdbc.update("""
            insert into academic.course_prerequisites (degree_course_id, course_id, prerequisite_id)
            select degree_course_id, id, ? from academic.courses where id = ?""", stranger.id(), course.id()))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    private static List<String> names(List<CoursePrerequisitesView> courses, CourseId id) {
        return courses.stream().filter(course -> course.id().equals(id.toString())).findFirst().orElseThrow()
            .prerequisites().stream().map(Item::name).toList();
    }

    private CourseId course(String degree, String name) {
        return new CourseId(jdbc.queryForObject("""
            select c.id from academic.courses c join academic.degree_courses d on d.id = c.degree_course_id
            where d.name = ? and c.name = ?""", UUID.class, degree, name));
    }
}
