package com.alex.unijourneybackend.modules.student.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.alex.unijourneybackend.common.application.events.PendingDomainEventsPublisher;
import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.course.infrastructure.persistence.CoursePersistenceAdapter;
import com.alex.unijourneybackend.modules.course.infrastructure.persistence.CoursePersistenceMapper;
import com.alex.unijourneybackend.modules.curriculum.application.query.getcurricula.GetCurriculaHandler;
import com.alex.unijourneybackend.modules.curriculum.application.query.getcurricula.GetCurriculaQuery;
import com.alex.unijourneybackend.modules.curriculum.application.service.CurriculumCatalogService;
import com.alex.unijourneybackend.modules.curriculum.infrastructure.persistence.JdbcCurriculumRepository;
import com.alex.unijourneybackend.modules.degree_course.infrastructure.persistence.DegreeCoursePersistenceAdapter;
import com.alex.unijourneybackend.modules.degree_course.infrastructure.persistence.DegreeCoursePersistenceMapper;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorRepositoryPort;
import com.alex.unijourneybackend.modules.student.application.port.out.EnrollmentPort;
import com.alex.unijourneybackend.modules.student.application.command.chooseelective.ChooseElectiveCommand;
import com.alex.unijourneybackend.modules.student.application.command.chooseelective.ChooseElectiveHandler;
import com.alex.unijourneybackend.modules.student.application.factory.StudentFactory;
import com.alex.unijourneybackend.modules.student.application.port.out.CourseBookingsPort;
import com.alex.unijourneybackend.modules.student.application.port.out.PassedCoursesPort;
import com.alex.unijourneybackend.modules.student.application.query.getelectives.GetElectivesHandler;
import com.alex.unijourneybackend.modules.student.application.query.getelectives.GetElectivesQuery;
import com.alex.unijourneybackend.modules.student.application.readmodel.CareerViewAssembler;
import com.alex.unijourneybackend.modules.student.application.readmodel.StudyPlanView;
import com.alex.unijourneybackend.modules.student.application.readmodel.StudyPlanViewAssembler;
import com.alex.unijourneybackend.modules.student.application.service.DegreeDeclarations;
import com.alex.unijourneybackend.modules.student.application.service.ElectiveCourses;
import com.alex.unijourneybackend.modules.student.application.service.StudentProfileService;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.model.StudyPlan;
import com.alex.unijourneybackend.modules.student.domain.service.RegisterGenerator;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.student.infrastructure.persistence.JdbcDegreeDeclarationRepository;
import com.alex.unijourneybackend.modules.student.infrastructure.persistence.StudentPersistenceAdapter;
import com.alex.unijourneybackend.modules.student.infrastructure.persistence.StudentTypeMapper;
import com.alex.unijourneybackend.modules.student.infrastructure.persistence.StudyPlanPersistenceMapper;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;
import com.alex.unijourneybackend.modules.user.application.api.AccountManagement;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/**
 * Enrolling with a curriculum and filling its slots, on a real Postgres with the dev seed and with transactions that
 * commit: the key between a slot and its course is checked there. Requires Docker.
 */
@Testcontainers
@DataJpaTest(properties = {
    "spring.cloud.vault.enabled=false",
    "spring.config.on-not-found=ignore",
    "DB_URL=jdbc:postgresql://replaced-by-service-connection/unused",
    "spring.flyway.locations=classpath:db/migration,classpath:db/seed"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({ StudentProfileService.class, StudentFactory.class, StudentPersistenceAdapter.class, StudentTypeMapper.class, StudyPlanPersistenceMapper.class,
    CareerViewAssembler.class, JdbcDegreeDeclarationRepository.class, StudyPlanViewAssembler.class, ElectiveCourses.class, ChooseElectiveHandler.class, GetElectivesHandler.class,
    CurriculumCatalogService.class, JdbcCurriculumRepository.class, GetCurriculaHandler.class, CoursePersistenceAdapter.class,
    CoursePersistenceMapper.class, DegreeCoursePersistenceAdapter.class, DegreeCoursePersistenceMapper.class })
class CurriculumEnrollmentIntegrationTest {

    /** Sofia Marchetti (V1023): "Gestione delle operations", one elective chosen and six to choose. */
    private static final UserId SOFIA = new UserId(UUID.fromString("77777777-0000-4000-8000-000000000016"));
    private static final String USERNAME = "sofia.marchetti@unijourney.test";
    /** An account that is not a student (V1018). */
    private static final UserId NEWCOMER = new UserId(UUID.fromString("adadadad-0000-4000-8000-000000000001"));

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7-alpine");

    @TestConfiguration
    static class Config {
        @Bean
        Clock clock() { return Clock.systemDefaultZone(); }
    }

    @MockitoBean private DegreeDeclarations declarations;
    @MockitoBean private EnrollmentPort enrollments;
    @MockitoBean private AccountDirectory accounts;
    @MockitoBean private AccountManagement accountManagement;
    @MockitoBean private ProfessorRepositoryPort professors;
    @MockitoBean private RegisterGenerator registers;
    @MockitoBean private PassedCoursesPort passedCourses;
    @MockitoBean private CourseBookingsPort bookings;
    @MockitoBean private PendingDomainEventsPublisher publisher;

    @Autowired private StudentProfileService profiles;
    @Autowired private StudentPersistenceAdapter students;
    @Autowired private GetCurriculaHandler curricula;
    @Autowired private GetElectivesHandler electives;
    @Autowired private ChooseElectiveHandler choose;
    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void setUp() {
        AccountSummary sofia = new AccountSummary(SOFIA, USERNAME, "Sofia", "Marchetti", LocalDate.of(2003, 3, 12), 23, null, null,
            null, null, null, null, Set.of(RoleType.STUDENT));
        when(accounts.findByUsername(USERNAME)).thenReturn(Optional.of(sofia));
        when(passedCourses.passedCourseIds(any())).thenReturn(Set.of());
        when(registers.generate()).thenReturn(new Register("199002"));
    }

    @Test
    void thePlanOfANewStudentIsACopyOfTheCurriculum() {
        assertThatThrownBy(() -> profiles.enroll(NEWCOMER, "INGEGNERIA INFORMATICA MAGISTRALE", "Automazione", "ORD270", null))
            .isInstanceOf(NoSuchElementException.class);

        profiles.enroll(NEWCOMER, "INGEGNERIA INFORMATICA MAGISTRALE", "Cybersecurity and Cloud", "ORD270", null);
        StudyPlan plan = students.findById(NEWCOMER).orElseThrow().getStudyPlan();

        assertThat(plan.getCurriculum()).contains("Cybersecurity and Cloud");
        assertThat(plan.getCourseIds()).hasSize(13);
        assertThat(plan.getSlots()).extracting(slot -> slot.yearOfStudy()).containsExactly(1, 2);
        assertThat(plan.openCfu()).isEqualTo(12);
        // second year in the first curriculum, first in this one
        assertThat(plan.placementOf(course("INGEGNERIA INFORMATICA MAGISTRALE", "cryptography"))).contains(1);

        // the profile removed and added again starts over, with the first curriculum when none is named
        students.delete(students.findById(NEWCOMER).orElseThrow());
        profiles.enroll(NEWCOMER, "INGEGNERIA GESTIONALE MAGISTRALE", null, "ORD270", null);
        StudyPlan again = students.findById(NEWCOMER).orElseThrow().getStudyPlan();
        assertThat(again.getCurriculum()).contains("Gestione delle operations");
        assertThat(again.getSlots()).hasSize(7);
        assertThat(jdbc.queryForObject("select count(*) from study.study_plan_slots where study_plan_id = ?", Integer.class, again.getId().id()))
            .isEqualTo(7);
    }

    @Test
    void aDegreeCourseWithoutCurriculaHasNone() {
        String without = jdbc.queryForObject("""
            select name from academic.degree_courses dc
            where not exists (select 1 from academic.curricula c where c.degree_course_id = dc.id) order by name limit 1""", String.class);

        assertThat(curricula.handle(new GetCurriculaQuery(without))).isEmpty();
    }

    @Test
    void theCatalogueShowsWhatEachCurriculumAsksFor() {
        assertThat(curricula.handle(new GetCurriculaQuery("INGEGNERIA GESTIONALE MAGISTRALE"))).satisfiesExactly(
            operations -> {
                assertThat(operations.name()).isEqualTo("Gestione delle operations");
                assertThat(operations.cfu()).isEqualTo(120);
                assertThat(operations.slots().get(0).options()).contains("lean production").hasSize(4);
                assertThat(operations.slots().get(2).options()).as("a free choice").isEmpty();
            },
            production -> assertThat(production.cfu()).isEqualTo(120));
    }

    @Test
    void aSlotIsFilledChangedAndEmptiedWithItsCourse() {
        StudyPlan plan = plan();
        UUID group = plan.getSlots().get(1).id();
        UUID free = plan.getSlots().get(2).id();

        // the group, without the course already chosen in the other slot
        assertThat(names(group)).containsExactlyInAnyOrder("gestione della supply chain", "affidabilità e manutenzione dei sistemi",
            "laboratorio di miglioramento continuo della sostenibilità dei processi");
        // a free choice: any other course of 6 CFU, not those of the plan
        assertThat(names(free)).contains("logistica industriale", "tecnologie di assemblaggio e disassemblaggio")
            .doesNotContain("lean production", "controllo di gestione", "tirocinio", "fabbrica digitale");

        StudyPlanView chosen = choose(group, "gestione della supply chain");
        assertThat(chosen.slots().get(1).course()).isEqualTo("gestione della supply chain");
        assertThat(chosen.courses()).extracting(course -> course.name()).contains("gestione della supply chain");
        choose(group, "gestione della supply chain");   // again: nothing changes

        choose(group, "affidabilità e manutenzione dei sistemi");
        verify(bookings).cancelOpenBookings(any(Student.class), eq(USERNAME), any());
        assertThat(plan().containsCourse(course("INGEGNERIA GESTIONALE MAGISTRALE", "gestione della supply chain"))).isFalse();

        assertThatThrownBy(() -> choose(group, "logistica industriale")).as("not in the group").isInstanceOf(StateConflictException.class);
        assertThatThrownBy(() -> choose(free, "fabbrica digitale")).as("12 CFU").isInstanceOf(StateConflictException.class);
        assertThatThrownBy(() -> choose(free, "lean production")).as("already in the plan").isInstanceOf(StateConflictException.class);

        // the previous version of the application takes a course out of the plan without knowing the slots
        CourseId course = course("INGEGNERIA GESTIONALE MAGISTRALE", "affidabilità e manutenzione dei sistemi");
        jdbc.update("delete from study.study_plan_courses where study_plan_id = ? and course_id = ?", plan.getId().id(), course.id());
        assertThat(plan().getSlots().get(1).isEmpty()).isTrue();
        assertThat(plan().getSlots()).extracting(slot -> slot.id()).containsExactlyElementsOf(plan.getSlots().stream().map(slot -> slot.id()).toList());
    }

    @Test
    void anElectiveInTheBookletStays() {
        when(passedCourses.passedCourseIds(any())).thenReturn(Set.of(course("INGEGNERIA GESTIONALE MAGISTRALE", "lean production")));
        UUID slot = plan().getSlots().get(0).id();

        assertThatThrownBy(() -> choose(slot, "affidabilità e manutenzione dei sistemi")).isInstanceOf(StateConflictException.class)
            .hasMessageContaining("booklet");
    }

    private StudyPlanView choose(UUID slot, String course) {
        return choose.handle(new ChooseElectiveCommand(USERNAME, slot, course, null));
    }

    private List<String> names(UUID slot) {
        return electives.handle(new GetElectivesQuery(USERNAME, slot, null)).stream().map(course -> course.name()).toList();
    }

    private StudyPlan plan() {
        return students.findById(SOFIA).orElseThrow().getStudyPlan();
    }

    private CourseId course(String degreeCourse, String name) {
        return new CourseId(jdbc.queryForObject("""
            select c.id from academic.courses c join academic.degree_courses dc on dc.id = c.degree_course_id
            where dc.name = ? and c.name = ?""", UUID.class, degreeCourse, name));
    }
}
