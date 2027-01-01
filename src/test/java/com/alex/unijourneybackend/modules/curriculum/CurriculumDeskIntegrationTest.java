package com.alex.unijourneybackend.modules.curriculum;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;

import java.time.Clock;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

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
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.alex.unijourneybackend.common.domain.exception.ConcurrentUpdateException;
import com.alex.unijourneybackend.common.domain.exception.DomainValidationException;
import com.alex.unijourneybackend.modules.course.domain.enums.CourseActivity;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.course.infrastructure.persistence.CoursePersistenceAdapter;
import com.alex.unijourneybackend.modules.course.infrastructure.persistence.CoursePersistenceMapper;
import com.alex.unijourneybackend.modules.curriculum.application.query.getcurricula.GetCurriculaHandler;
import com.alex.unijourneybackend.modules.curriculum.application.query.getcurricula.GetCurriculaQuery;
import com.alex.unijourneybackend.modules.curriculum.application.readmodel.CurriculumDeskView;
import com.alex.unijourneybackend.modules.curriculum.application.readmodel.CurriculumDeskView.Published;
import com.alex.unijourneybackend.modules.curriculum.application.readmodel.CurriculumDraftView;
import com.alex.unijourneybackend.modules.curriculum.application.readmodel.CurriculumDraftView.Check;
import com.alex.unijourneybackend.modules.curriculum.application.readmodel.CurriculumView;
import com.alex.unijourneybackend.modules.curriculum.application.service.CurriculumCatalogService;
import com.alex.unijourneybackend.modules.curriculum.application.service.CurriculumDesk;
import com.alex.unijourneybackend.modules.curriculum.domain.exception.CurriculumNameTakenException;
import com.alex.unijourneybackend.modules.curriculum.domain.exception.CurriculumNotReadyException;
import com.alex.unijourneybackend.modules.curriculum.domain.exception.LastCurriculumException;
import com.alex.unijourneybackend.modules.curriculum.domain.model.Curriculum.ElectiveSlot;
import com.alex.unijourneybackend.modules.curriculum.domain.model.CurriculumId;
import com.alex.unijourneybackend.modules.curriculum.domain.model.RuleCheck.Rule;
import com.alex.unijourneybackend.modules.curriculum.infrastructure.persistence.JdbcCurriculumDraftRepository;
import com.alex.unijourneybackend.modules.curriculum.infrastructure.persistence.JdbcCurriculumRepository;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.degree_course.infrastructure.persistence.DegreeCoursePersistenceAdapter;
import com.alex.unijourneybackend.modules.degree_course.infrastructure.persistence.DegreeCoursePersistenceMapper;
import com.alex.unijourneybackend.modules.prerequisite.application.service.PrerequisiteAdministration;
import com.alex.unijourneybackend.modules.prerequisite.infrastructure.persistence.JdbcPrerequisiteRepository;
import com.alex.unijourneybackend.modules.professor_duty.application.api.ProfessorDuties;
import com.alex.unijourneybackend.modules.professor_duty.domain.exception.DutyNotEntrustedException;
import com.alex.unijourneybackend.modules.professor_duty.domain.model.Duty;
import com.alex.unijourneybackend.modules.regulation.application.service.RegulationAdministration;
import com.alex.unijourneybackend.modules.regulation.infrastructure.persistence.JdbcRegulationRepository;

/** On a real Postgres with the dev seed; each test is rolled back. Requires Docker. */
@Testcontainers
@DataJpaTest(properties = {
    "spring.cloud.vault.enabled=false",
    "spring.config.on-not-found=ignore",
    "DB_URL=jdbc:postgresql://replaced-by-service-connection/unused",
    "spring.flyway.locations=classpath:db/migration,classpath:db/seed"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({ CurriculumDesk.class, CurriculumCatalogService.class, GetCurriculaHandler.class, JdbcCurriculumRepository.class,
    JdbcCurriculumDraftRepository.class, CoursePersistenceAdapter.class, CoursePersistenceMapper.class, DegreeCoursePersistenceAdapter.class,
    DegreeCoursePersistenceMapper.class, PrerequisiteAdministration.class, JdbcPrerequisiteRepository.class, RegulationAdministration.class, JdbcRegulationRepository.class,
    CurriculumDeskIntegrationTest.Time.class })
class CurriculumDeskIntegrationTest {

    @TestConfiguration
    static class Time {
        @Bean Clock clock() { return Clock.systemUTC(); }
    }

    private static final String ADA = "ada@unijourney.test";
    private static final String GL = "INGEGNERIA GESTIONALE";
    private static final String IL = "INGEGNERIA INFORMATICA E DELL'AUTOMAZIONE";
    private static final String IM = "INGEGNERIA INFORMATICA MAGISTRALE";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7-alpine");

    @Autowired private CurriculumDesk desk;
    @Autowired private CurriculumCatalogService catalogue;
    @Autowired private GetCurriculaHandler offered;
    @Autowired private JdbcTemplate jdbc;
    @MockitoBean private ProfessorDuties duties;   // by default everything is entrusted

    /** Whatever is offered today could be published again, the internship of IL aside: its regolamento has none there. */
    @Test
    void theSeededCurriculaRespectTheRules() {
        for (String degree : List.of(GL, "INGEGNERIA GESTIONALE MAGISTRALE", IL, IM))
            for (Published one : desk.ofDegreeCourse(ADA, degree).curricula())
                assertThat(blocking(desk.revise(ADA, id(one.id())))).as("%s, %s", degree, one.name())
                    .isEqualTo(degree.equals(IL) ? List.of(Rule.INTERNSHIP) : List.of());
    }

    @Test
    void aNewCurriculumIsOfferedOnlyOncePublished() {
        CurriculumDraftView draft = desk.create(ADA, GL, " Logistica ", null, id(published(GL, "Industriale").id()));
        assertThat(draft.publishable()).isTrue();
        assertThat(draft.revision()).isFalse();
        assertThat(names(GL)).doesNotContain("Logistica");

        CurriculumDeskView after = desk.publish(ADA, id(draft.id()), draft.version());

        assertThat(after.drafts()).isEmpty();
        assertThat(names(GL)).containsExactly("Industriale", "Infrastrutture", "Informazione", "Logistica");
        CurriculumView original = offered(GL, "Industriale");
        assertThat(offered(GL, "Logistica")).usingRecursiveComparison().ignoringFields("name", "description").isEqualTo(original);
    }

    @Test
    void aDraftIsSavedIncompleteButNotPublished() {
        CurriculumDraftView empty = desk.create(ADA, GL, "Vuoto", "", null);
        CurriculumDraftView saved = save(empty, List.of(course(GL, "analisi matematica")), List.of(new ElectiveSlot(3, 2, 12, Set.of())));

        assertThat(saved.version()).isEqualTo(empty.version() + 1);
        assertThat(blocking(saved)).contains(Rule.TOTAL_CFU, Rule.INTERNSHIP, Rule.FINAL_EXAM).doesNotContain(Rule.FREE_CHOICE_CFU);
        assertThat(desk.draft(ADA, id(saved.id()))).usingRecursiveComparison().isEqualTo(saved);
        assertThatThrownBy(() -> desk.publish(ADA, id(saved.id()), saved.version())).isInstanceOf(CurriculumNotReadyException.class);
    }

    @Test
    void aRevisionReplacesTheCurriculumAndNotTheStudyPlans() {
        long plannedBefore = jdbc.queryForObject("select count(*) from study.study_plan_courses", Long.class);
        Published published = published(GL, "Industriale");
        CurriculumDraftView draft = desk.revise(ADA, id(published.id()));
        assertThat(desk.revise(ADA, id(published.id())).version()).as("the same draft").isEqualTo(draft.version());

        CurriculumDraftView changed = desk.save(ADA, id(draft.id()), draft.version(), draft.name(), "Nuova descrizione.", courses(draft), slots(draft));
        desk.publish(ADA, id(draft.id()), changed.version());

        assertThat(names(GL)).startsWith("Industriale");
        assertThat(offered(GL, "Industriale").description()).isEqualTo("Nuova descrizione.");
        assertThat(jdbc.queryForObject("select count(*) from study.study_plan_courses", Long.class)).isEqualTo(plannedBefore);
        CurriculumDraftView again = desk.revise(ADA, id(published.id()));
        assertThatThrownBy(() -> desk.save(ADA, id(again.id()), again.version(), "Altro nome", null, courses(again), slots(again)))
            .as("plans and registrations hold the name").isInstanceOf(DomainValidationException.class);
    }

    /** One course of a seeded curriculum is taught a year earlier there. */
    @Test
    void theYearACurriculumGaveACourseSurvivesASave() {
        List<CurriculumDraftView> moved = desk.ofDegreeCourse(ADA, IM).curricula().stream().map(one -> desk.revise(ADA, id(one.id())))
            .filter(draft -> draft.courses().stream().anyMatch(course -> course.yearOfStudy() != null)).toList();

        assertThat(moved).isNotEmpty().allSatisfy(draft ->
            assertThat(save(draft, courses(draft), slots(draft)).courses()).containsExactlyInAnyOrderElementsOf(draft.courses()));
    }

    @Test
    void whoSavesOrPublishesOnAnOlderVersionIsRefused() {
        CurriculumDraftView draft = desk.create(ADA, GL, "Logistica", null, id(published(GL, "Industriale").id()));
        save(draft, courses(draft), slots(draft));

        assertThatThrownBy(() -> save(draft, List.of(), List.of())).isInstanceOf(ConcurrentUpdateException.class);
        assertThatThrownBy(() -> desk.publish(ADA, id(draft.id()), draft.version())).isInstanceOf(ConcurrentUpdateException.class);
    }

    @Test
    void namesAreUniqueAndCoursesOfTheDegreeCourse() {
        assertThatThrownBy(() -> desk.create(ADA, GL, "industriale", null, null)).isInstanceOf(CurriculumNameTakenException.class);
        desk.create(ADA, GL, "Uno", null, null);
        CurriculumDraftView two = desk.create(ADA, GL, "Due", null, null);

        assertThatThrownBy(() -> desk.save(ADA, id(two.id()), two.version(), "Uno", null, List.of(), List.of()))
            .isInstanceOf(CurriculumNameTakenException.class);
        assertThatThrownBy(() -> save(two, List.of(course(IL, "chimica")), List.of())).isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(() -> save(two, List.of(), List.of(new ElectiveSlot(4, 1, 6, Set.of())))).isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(() -> desk.create(ADA, GL, "Tre", null, id(published(IL, "Automazione").id()))).isInstanceOf(NoSuchElementException.class);
    }

    @Test
    void aWithdrawnCurriculumIsNotOfferedButHonouredForAWhile() {
        DegreeCourseId degree = degreeCourse(GL);
        CurriculumId first = id(published(GL, "Industriale").id());

        desk.withdraw(ADA, first);
        desk.withdraw(ADA, first);   // safe to repeat

        assertThat(names(GL)).containsExactly("Infrastrutture", "Informazione");
        assertThat(catalogue.choose(degree, null).orElseThrow().name()).isEqualTo("Infrastrutture");
        assertThat(catalogue.choose(degree, "Industriale")).as("a registration that waits for its e-mail").isPresent();
        jdbc.update("update academic.curricula set withdrawn_at = now() - interval '3 days' where id = ?", first.id());
        assertThatThrownBy(() -> catalogue.choose(degree, "Industriale")).isInstanceOf(NoSuchElementException.class);

        desk.offerAgain(ADA, first);
        assertThat(names(GL)).startsWith("Industriale");
    }

    @Test
    void theLastOneStays() {
        List<Published> all = desk.ofDegreeCourse(ADA, IL).curricula();
        CurriculumDeskView after = desk.withdraw(ADA, id(all.getFirst().id()));

        assertThat(after.curricula()).extracting(Published::withdrawable).containsOnly(false);
        assertThatThrownBy(() -> desk.withdraw(ADA, id(all.getLast().id()))).isInstanceOf(LastCurriculumException.class);
    }

    @Test
    void withoutTheDutyNothingIsPossible() {
        CurriculumDraftView draft = desk.create(ADA, GL, "Logistica", null, null);
        CurriculumId published = id(published(GL, "Industriale").id());
        doThrow(new DutyNotEntrustedException("no")).when(duties).require(eq(ADA), eq(Duty.CURRICULA), any());

        assertThat(List.<org.assertj.core.api.ThrowableAssert.ThrowingCallable>of(
            () -> desk.ofDegreeCourse(ADA, GL),
            () -> desk.draft(ADA, id(draft.id())),
            () -> desk.create(ADA, GL, "Altro", null, null),
            () -> desk.revise(ADA, published),
            () -> save(draft, List.of(), List.of()),
            () -> desk.discard(ADA, id(draft.id())),
            () -> desk.publish(ADA, id(draft.id()), draft.version()),
            () -> desk.withdraw(ADA, published),
            () -> desk.offerAgain(ADA, published)
        )).allSatisfy(call -> assertThatThrownBy(call).isInstanceOf(DutyNotEntrustedException.class));
    }

    @Test
    void aDiscardedDraftLeavesTheCurriculumAlone() {
        CurriculumDraftView draft = desk.revise(ADA, id(published(GL, "Industriale").id()));
        desk.discard(ADA, id(draft.id()));

        assertThatThrownBy(() -> desk.draft(ADA, id(draft.id()))).isInstanceOf(NoSuchElementException.class);
        assertThat(names(GL)).contains("Industriale");
    }

    @Test
    void theCatalogueTellsInternshipAndFinalExamApart() {
        assertThat(desk.ofDegreeCourse(ADA, IL).courses().stream().filter(course -> course.activity() != CourseActivity.TAUGHT)
            .map(course -> course.name())).containsExactlyInAnyOrder("tirocinio", "prova finale");
        assertThat(desk.ofDegreeCourse(ADA, IL).drafts()).singleElement()
            .satisfies(draft -> assertThat(desk.draft(ADA, id(draft.id())).publishable()).isFalse());
    }

    private CurriculumDraftView save(CurriculumDraftView draft, List<CourseId> courses, List<ElectiveSlot> slots) {
        return desk.save(ADA, id(draft.id()), draft.version(), draft.name(), draft.description(), courses, slots);
    }

    private static List<CourseId> courses(CurriculumDraftView draft) {
        return draft.courses().stream().map(course -> new CourseId(UUID.fromString(course.id()))).toList();
    }

    private static List<ElectiveSlot> slots(CurriculumDraftView draft) {
        return draft.slots().stream().map(slot -> new ElectiveSlot(slot.yearOfStudy(), slot.semester(), slot.cfu(),
            slot.options().stream().map(id -> new CourseId(UUID.fromString(id))).collect(Collectors.toSet()))).toList();
    }

    private static List<Rule> blocking(CurriculumDraftView draft) {
        return draft.checks().stream().filter(check -> check.blocking() && !check.satisfied()).map(Check::rule).toList();
    }

    private List<String> names(String degree) {
        return offered.handle(new GetCurriculaQuery(degree)).stream().map(CurriculumView::name).toList();
    }

    private CurriculumView offered(String degree, String name) {
        return offered.handle(new GetCurriculaQuery(degree)).stream().filter(one -> one.name().equals(name)).findFirst().orElseThrow();
    }

    private Published published(String degree, String name) {
        return desk.ofDegreeCourse(ADA, degree).curricula().stream().filter(one -> one.name().equals(name)).findFirst().orElseThrow();
    }

    private static CurriculumId id(String id) { return new CurriculumId(UUID.fromString(id)); }

    private DegreeCourseId degreeCourse(String name) {
        return new DegreeCourseId(jdbc.queryForObject("select id from academic.degree_courses where name = ?", UUID.class, name));
    }

    private CourseId course(String degree, String name) {
        return new CourseId(jdbc.queryForObject("""
            select c.id from academic.courses c join academic.degree_courses d on d.id = c.degree_course_id
            where d.name = ? and c.name = ?""", UUID.class, degree, name));
    }
}
