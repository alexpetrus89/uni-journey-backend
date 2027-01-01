package com.alex.unijourneybackend.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.alex.unijourneybackend.common.application.audit.AuditOutcome;
import com.alex.unijourneybackend.common.application.audit.AuditRecord;
import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.modules.admin.domain.model.AdminPermission;
import com.alex.unijourneybackend.modules.admin.infrastructure.persistence.AdminJpaEntity;
import com.alex.unijourneybackend.modules.audit.application.readmodel.AuditEntryView;
import com.alex.unijourneybackend.modules.audit.application.readmodel.AuditSearch;
import com.alex.unijourneybackend.modules.audit.infrastructure.persistence.JdbcAuditEventRepository;
import com.alex.unijourneybackend.modules.user.infrastructure.scheduling.DeletedAccountAnonymizer;

import jakarta.persistence.EntityManager;
import tools.jackson.databind.ObjectMapper;

/**
 * Migrates an empty Postgres with Flyway (schema + dev seed) and starts Hibernate with
 * {@code ddl-auto=validate}: if a JPA entity and the migrated schema diverge, the context does not
 * start and the test fails. Requires Docker.
 */
@Testcontainers
@DataJpaTest(properties = {
    "spring.cloud.vault.enabled=false",
    // application.properties imports Vault as mandatory config data: ignore it when Vault is off
    "spring.config.on-not-found=ignore",
    "DB_URL=jdbc:postgresql://replaced-by-service-connection/unused",
    "spring.flyway.locations=classpath:db/migration,classpath:db/seed",
    "spring.jpa.hibernate.ddl-auto=validate"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class FlywaySchemaIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7-alpine");

    @Autowired
    private EntityManager em;

    @Autowired
    private DataSource dataSource;

    @Test
    void migrationsApplyInOrderAndMatchTheJpaMapping() {
        Number failed = (Number) em
            .createNativeQuery("select count(*) from flyway_schema_history where success = false")
            .getSingleResult();

        assertThat(failed.longValue()).isZero();
    }

    @Test
    void devSeedPopulatesTheWholeChain() {
        assertThat(count("academic.degree_courses")).isPositive();
        assertThat(count("academic.courses")).isPositive();
        assertThat(count("study.study_plan_courses")).isPositive();
        assertThat(count("people.students")).isPositive();
        assertThat(count("academic.examination_appeals")).isPositive();
    }

    @Test
    void everySeededStudyPlanAddsUpToItsCfu() {
        // what a new student gets: a curriculum with its elective slots or, without curricula, the whole degree course
        String plans = """
            with plan (degree, name, year, cfu) as (
                select dc.id, cu.name, coalesce(cc.year_of_study, c.year_of_study), c.cfu
                from academic.curricula cu
                join academic.degree_courses dc on dc.id = cu.degree_course_id
                join academic.curriculum_courses cc on cc.curriculum_id = cu.id
                join academic.courses c on c.id = cc.course_id
                union all
                select cu.degree_course_id, cu.name, s.year_of_study, s.cfu
                from academic.curricula cu join academic.curriculum_slots s on s.curriculum_id = cu.id
                union all
                select c.degree_course_id, '', c.year_of_study, c.cfu
                from academic.courses c
                where not exists (select 1 from academic.curricula cu where cu.degree_course_id = c.degree_course_id))
            """;

        // about 60 a year: the Politecnico di Bari plans (V1015) spread them e.g. 57/60/63
        assertThat(em.createNativeQuery(plans + "select degree, name, year from plan group by degree, name, year having sum(cfu) not between 54 and 66")
            .getResultList()).as("years far from 60 CFU").isEmpty();
        assertThat(em.createNativeQuery(plans + """
            select dc.name, p.name, sum(p.cfu) from plan p join academic.degree_courses dc on dc.id = p.degree
            group by dc.name, dc.graduation_class, p.name
            having sum(p.cfu) <> case dc.graduation_class when 'BACHELOR' then 180 else 120 end""")
            .getResultList()).as("bachelors with 180 CFU, masters with 120").isEmpty();
        assertThat(scalar("select count(*) from academic.curricula")).isEqualTo(10);
    }

    @Test
    void everyGroupOfASeededCurriculumOffersAChoiceOfTheRightCfu() {
        assertThat(scalar("""
            select count(*) from academic.curriculum_slot_options o
            join academic.curriculum_slots s on s.id = o.slot_id
            join academic.courses c on c.id = o.course_id
            where c.cfu <> s.cfu""")).as("options that cannot fill their slot").isZero();
        assertThat(scalar("""
            select count(*) from (
                select 1 from academic.curriculum_slot_options group by slot_id having count(*) < 2) alone"""))
            .as("groups with nothing to choose").isZero();
    }

    @Test
    void integratedCoursesAddUpAndHaveModuleResultsInEveryState() {
        assertThat(scalar("""
            select count(*) from academic.courses c
            where exists (select 1 from academic.course_modules m where m.course_id = c.id)
              and c.cfu <> (select sum(m.cfu) from academic.course_modules m where m.course_id = c.id)
            """)).as("integrated courses whose modules do not add up").isZero();
        assertThat(scalar("select count(*) from academic.course_modules")).as("modules").isPositive();
        assertThat(scalar("select count(*) from academic.module_results where examination_id is not null"))
            .as("modules recorded with their course").isPositive();
        assertThat(scalar("select count(*) from academic.module_results where examination_id is null"))
            .as("modules passed, course in progress").isPositive();
        assertThat(scalar("""
            select count(*) from academic.examination_outcomes o
            join academic.examination_appeals a using (examination_appeal_id)
            where a.module_id is not null and o.graded and not o.accepted and o.grade >= 18
            """)).as("module grades waiting for the student").isPositive();
    }

    @Test
    void seededStudentsHaveExamsInEveryState() {
        assertThat(count("academic.examinations")).as("booklet entries").isGreaterThan(50);
        assertThat(scalar("select count(*) from academic.examination_outcomes where graded and not accepted and present and grade >= 18"))
            .as("passed outcomes waiting for the student").isPositive();
        assertThat(scalar("""
            select count(*) from academic.examination_appeal_registers r
            join academic.examination_appeals a using (examination_appeal_id)
            where a.date <= current_date
              and not exists (select 1 from academic.examination_outcomes o
                              where o.examination_appeal_id = r.examination_appeal_id and o.register = r.register)
            """)).as("exams waiting for the professor's grade").isPositive();
        assertThat(scalar("""
            select count(*) from academic.examination_appeals a
            where a.date > current_date
              and not exists (select 1 from academic.examination_appeal_registers r where r.examination_appeal_id = a.examination_appeal_id)
            """)).as("open appeals to book").isPositive();
    }

    /** V1021: every course has its semester, and the students of the seed still have something to book. */
    @Test
    void seededCoursesHaveASemesterAndMostStudentsAnExamToBook() {
        assertThat(scalar("select count(*) from academic.courses where semester is null")).as("courses without a semester").isZero();
        assertThat(scalar("""
            select count(*) from (
                select dc.id from academic.degree_courses dc join academic.courses c on c.degree_course_id = dc.id
                group by dc.id, c.year_of_study having count(distinct c.semester) < 2) uneven
            """)).as("years taught in one semester only").isZero();
        // enrolled in an earlier academic year: first-year exams are open whatever day the test runs
        assertThat(scalar("""
            select count(*) from people.students
            where status = 'ACTIVE' and enrolled_on < make_date(extract(year from current_date - interval '8 months')::int, 9, 1)
            """)).as("students past their first year").isGreaterThan(6);
    }

    /** V1020: the first career closed, the second with every course of its plan in the booklet. */
    @Test
    void aSeededStudentIsOneStepFromTheSecondDegree() {
        assertThat(scalar("select count(*) from people.students where register = '100014' and status = 'GRADUATED' and not is_current"))
            .as("bachelor completed").isEqualTo(1);
        assertThat(scalar("select count(*) from people.students where register = '100015' and status = 'ACTIVE' and is_current"))
            .as("master in progress").isEqualTo(1);
        assertThat(scalar("""
            select count(*) from people.students s
            join study.study_plan_courses p on p.study_plan_id = s.study_plan_id
            where s.register in ('100014', '100015')
              and not exists (select 1 from academic.examinations e where e.register = s.register and e.course_id = p.course_id)
            """)).as("plan courses missing from the booklets").isZero();
    }

    @Test
    void auditRecordsCannotBeChanged() {
        insertAuditRecord("now()");

        assertThatThrownBy(() -> em.createNativeQuery("update audit.audit_event set actor = 'someone else'").executeUpdate())
            .hasStackTraceContaining("append-only");
    }

    @Test
    void recentAuditRecordsCannotBeDeleted() {
        insertAuditRecord("now() - interval '1 day'");

        assertThatThrownBy(() -> em.createNativeQuery("delete from audit.audit_event").executeUpdate())
            .hasStackTraceContaining("younger than one year");
    }

    @Test
    void auditRecordsPastTheMinimumRetentionCanBeDeleted() {
        insertAuditRecord("now() - interval '2 years'");

        assertThat(em.createNativeQuery("delete from audit.audit_event").executeUpdate()).isEqualTo(1);
    }

    /** What the caller typed must not decide whether the attempt leaves a trace. */
    @Test
    void auditRecordsAreKeptWhateverTheCallerTyped() {
        JdbcAuditEventRepository repository =
            new JdbcAuditEventRepository(new NamedParameterJdbcTemplate(dataSource), new ObjectMapper());

        repository.append(new AuditRecord(Instant.now(), null, null, "SIGN_IN", new AuditTarget("ACCOUNT", "x".repeat(400)),
            AuditOutcome.FAILURE, "BAD_CREDENTIALS", null, Map.of("method", "pass\0word")));
        repository.append(new AuditRecord(Instant.now().minusSeconds(1), null, null, "SIGN_IN", new AuditTarget("ACCOUNT", "a\0b"),
            AuditOutcome.FAILURE, "BAD_CREDENTIALS", null, null));

        List<AuditEntryView> entries = repository.search(AuditSearch.none(), new PageQuery(0, 10)).content();
        assertThat(entries).extracting(entry -> entry.targetId()) // NOSONAR java:S1612
            .containsExactly("x".repeat(254) + "…", "a\uFFFDb");
        assertThat(entries.getFirst().details()).containsEntry("method", "pass\uFFFDword");
    }

    @Test
    void auditSearchAppliesOnlyTheGivenFilters() {
        JdbcAuditEventRepository repository =
            new JdbcAuditEventRepository(new NamedParameterJdbcTemplate(dataSource), new ObjectMapper());
        Instant now = Instant.now();
        repository.append(new AuditRecord(now.minusSeconds(60), "a_b@example.com", "ADMIN", "UNLOCK_ACCOUNT",
            new AuditTarget("ACCOUNT", "target-1"), AuditOutcome.SUCCESS, null, null, Map.of("key", "value")));
        repository.append(new AuditRecord(now.minusSeconds(7200), "axb@example.com", "ADMIN", "SIGN_IN",
            null, AuditOutcome.FAILURE, "BAD_CREDENTIALS", null, null));
        PageQuery page = new PageQuery(0, 10);

        PageResult<AuditEntryView> all = repository.search(AuditSearch.none(), page);
        assertThat(all.content()).extracting(entry -> entry.action()) // NOSONAR java:S1612
            .containsExactly("UNLOCK_ACCOUNT", "SIGN_IN");
        assertThat(all.content().getFirst().targetType()).isEqualTo("ACCOUNT");
        assertThat(all.content().getFirst().targetId()).isEqualTo("target-1");

        List<AuditSearch> matchingTheFirstOnly = List.of(
            new AuditSearch("A_B", " ", null, null, null, null, null),
            new AuditSearch(null, "UNLOCK_ACCOUNT", null, null, null, null, null),
            new AuditSearch(null, null, "ACCOUNT", null, null, null, null),
            new AuditSearch(null, null, null, "TARGET", null, null, null),
            new AuditSearch(null, null, null, null, "SUCCESS", null, null),
            new AuditSearch(null, null, null, null, null, now.minusSeconds(3600), null),
            new AuditSearch("a_b", "UNLOCK_ACCOUNT", "ACCOUNT", "target-1", "SUCCESS", now.minusSeconds(3600), now));
        assertThat(matchingTheFirstOnly).isNotEmpty().allSatisfy(search -> assertThat(repository.search(search, page).content())
            .extracting(entry -> entry.action()).containsExactly("UNLOCK_ACCOUNT")); // NOSONAR java:S1612
        assertThat(repository.search(new AuditSearch(null, null, null, null, null, null, now.minusSeconds(3600)), page).content())
            .extracting(entry -> entry.action()).containsExactly("SIGN_IN"); // NOSONAR java:S1612
    }

    @Test
    void accountsDeletedLongAgoLoseTheirPersonalData() {
        Object id = em.createNativeQuery("select id from auth.users where document_number is not null").getSingleResult();
        em.createNativeQuery("update auth.users set deleted = true, updated_at = now() - interval '3 years' where id = :id")
            .setParameter("id", id).executeUpdate();

        int anonymized = new DeletedAccountAnonymizer(new NamedParameterJdbcTemplate(dataSource), Duration.ofDays(730)).anonymize();

        assertThat(anonymized).isEqualTo(1);
        Object[] row = (Object[]) em.createNativeQuery("select username, first_name, tax_code, phone, document_number, postal_code from auth.users where id = :id")
            .setParameter("id", id).getSingleResult();
        assertThat((String) row[0]).startsWith("deleted-").endsWith("@anonymized.invalid");
        assertThat(row[1]).isEqualTo("Deleted");
        assertThat((String) row[2]).startsWith("ANON");
        assertThat(row[3]).isNull();
        assertThat(row[4]).isNull();
        assertThat(row[5]).isNull();
        assertThat(count("people.external_degrees")).isZero();
        // a second run finds nothing left to do
        assertThat(new DeletedAccountAnonymizer(new NamedParameterJdbcTemplate(dataSource), Duration.ofDays(730)).anonymize()).isZero();
    }

    @Test
    void bookletGradesStayOnTheThirtyScale() {
        assertThatThrownBy(() -> em.createNativeQuery(
                "update academic.examinations set grade = 45 where id = (select id from academic.examinations limit 1)")
            .executeUpdate())
            .hasStackTraceContaining("ck_examinations_grade");
    }

    @Test
    void honorsOnlyWithThirty() {
        assertThatThrownBy(() -> em.createNativeQuery("""
                update academic.examination_outcomes set grade = 25, with_honors = true
                where outcome_id = (select min(outcome_id) from academic.examination_outcomes)
                """).executeUpdate())
            .hasStackTraceContaining("ck_examination_outcomes_honors");
    }

    @Test
    void anAppealCannotNameAModuleOfAnotherCourse() {
        assertThatThrownBy(() -> em.createNativeQuery("""
                update academic.examination_appeals
                set module_id = (select id from academic.course_modules limit 1)
                where examination_appeal_id = (
                    select a.examination_appeal_id from academic.examination_appeals a
                    where a.course_id <> (select course_id from academic.course_modules limit 1)
                    limit 1)
                """).executeUpdate())
            .hasStackTraceContaining("fk_examination_appeals_module");
    }

    @Test
    void integratedCourseModulesMayDisagreeWithinTheTransactionButNotAtCommit() {
        Object courseId = em.createNativeQuery("select course_id from academic.course_modules limit 1").getSingleResult();

        // the check is deferred to COMMIT: an intermediate state is allowed...
        em.createNativeQuery("update academic.course_modules set cfu = cfu + 1 where course_id = :id and position = 1")
            .setParameter("id", courseId).executeUpdate();
        // ...and SET CONSTRAINTS runs it now (the test transaction never commits)
        assertThatThrownBy(() -> em.createNativeQuery("set constraints all immediate").executeUpdate())
            .hasStackTraceContaining("CFU, the course has");
    }

    @Test
    void integratedCourseCfuCanBeRedistributedAcrossStatements() {
        Object courseId = em.createNativeQuery("select course_id from academic.course_modules limit 1").getSingleResult();

        em.createNativeQuery("update academic.course_modules set cfu = cfu + 1 where course_id = :id and position = 1")
            .setParameter("id", courseId).executeUpdate();
        em.createNativeQuery("update academic.course_modules set cfu = cfu - 1 where course_id = :id and position = 2")
            .setParameter("id", courseId).executeUpdate();

        em.createNativeQuery("set constraints all immediate").executeUpdate();
    }

    @Test
    void aCourseCannotChangeItsCfuWithoutItsModules() {
        assertThatThrownBy(() -> {
            em.createNativeQuery("""
                update academic.courses set cfu = cfu + 3
                where id = (select course_id from academic.course_modules limit 1)
                """).executeUpdate();
            em.createNativeQuery("set constraints all immediate").executeUpdate();
        }).hasStackTraceContaining("CFU, the course has");
    }

    /** After a way back to the previous version, the table may name a panel only the newer one knows. */
    @Test
    void anAdminPanelOfANewerVersionIsNotGrantedAndBreaksNothing() {
        em.createNativeQuery("alter table people.admin_permissions drop constraint ck_admin_permissions_permission").executeUpdate();
        em.createNativeQuery("""
            insert into people.admin_permissions (admin_id, permission)
            select distinct admin_id, 'PANEL_OF_TOMORROW' from people.admin_permissions
            """).executeUpdate();
        AdminJpaEntity admin = em.createQuery("select a from AdminJpaEntity a where a.superAdmin = false", AdminJpaEntity.class)
            .getResultList().getFirst();

        assertThat(admin.getPermissions()).isNotEmpty()
            .hasSize((int) scalar("select count(*) - 1 from people.admin_permissions where admin_id = '" + admin.getId() + "'"));

        admin.replacePermissions(Set.of(AdminPermission.STUDENTS));
        em.flush();
        em.clear();
        assertThat(em.find(AdminJpaEntity.class, admin.getId()).getPermissions()).containsExactly(AdminPermission.STUDENTS);
    }

    private void insertAuditRecord(String occurredAt) {
        em.createNativeQuery("""
            insert into audit.audit_event (id, occurred_at, actor, action, target_type, target_id, outcome)
            values (gen_random_uuid(), %s, 'admin@example.com', 'UNLOCK_ACCOUNT', 'ACCOUNT', 'x', 'SUCCESS')
            """.formatted(occurredAt)).executeUpdate();
    }

    private long scalar(String sql) {
        return ((Number) em.createNativeQuery(sql).getSingleResult()).longValue();
    }

    private long count(String table) {
        return ((Number) em.createNativeQuery("select count(*) from " + table).getSingleResult()).longValue();
    }
}
