package com.alex.unijourneybackend.modules.examination_appeal.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.alex.unijourneybackend.modules.examination_appeal.application.support.ExamAccess;
import com.alex.unijourneybackend.modules.examination_appeal.application.support.MissingPrerequisites;
import com.alex.unijourneybackend.modules.degree_course.infrastructure.persistence.DegreeCoursePersistenceAdapter;
import com.alex.unijourneybackend.modules.degree_course.infrastructure.persistence.DegreeCoursePersistenceMapper;
import com.alex.unijourneybackend.modules.prerequisite.application.service.PrerequisiteAdministration;
import com.alex.unijourneybackend.modules.prerequisite.infrastructure.persistence.JdbcPrerequisiteRepository;
import com.alex.unijourneybackend.modules.course.infrastructure.persistence.CoursePersistenceMapper;
import com.alex.unijourneybackend.modules.course.infrastructure.persistence.CoursePersistenceAdapter;
import com.alex.unijourneybackend.modules.examination.infrastructure.persistence.ExaminationPersistenceAdapter;
import com.alex.unijourneybackend.modules.examination.infrastructure.persistence.ExaminationPersistenceMapper;
import com.alex.unijourneybackend.modules.examination.infrastructure.persistence.ModuleResultPersistenceAdapter;
import com.alex.unijourneybackend.modules.examination_appeal.application.support.AppealAudience;
import com.alex.unijourneybackend.modules.examination_appeal.infrastructure.persistence.ExaminationAppealPersistenceAdapter;
import com.alex.unijourneybackend.modules.examination_appeal.infrastructure.persistence.ExaminationAppealPersistenceMapper;
import com.alex.unijourneybackend.modules.regulation.application.service.RegulationAdministration;
import com.alex.unijourneybackend.modules.regulation.infrastructure.persistence.JdbcRegulationRepository;
import com.alex.unijourneybackend.modules.student.application.api.ConditionalEnrollments;
import com.alex.unijourneybackend.modules.student.infrastructure.persistence.StudentPersistenceAdapter;
import com.alex.unijourneybackend.modules.student.infrastructure.persistence.StudentTypeMapper;
import com.alex.unijourneybackend.modules.student.infrastructure.persistence.StudyPlanPersistenceMapper;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

import jakarta.persistence.EntityManager;

/** Who is told of a new appeal, on a real Postgres with the dev seed. Requires Docker. */
@Testcontainers
@DataJpaTest(properties = {
    "spring.cloud.vault.enabled=false",
    "spring.config.on-not-found=ignore",
    "DB_URL=jdbc:postgresql://replaced-by-service-connection/unused",
    "spring.flyway.locations=classpath:db/migration,classpath:db/seed"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({ AppealAudience.class, ExamAccess.class, RegulationAdministration.class, JdbcRegulationRepository.class, MissingPrerequisites.class, PrerequisiteAdministration.class, JdbcPrerequisiteRepository.class,
    DegreeCoursePersistenceAdapter.class, DegreeCoursePersistenceMapper.class, CoursePersistenceAdapter.class, CoursePersistenceMapper.class, ExaminationAppealPersistenceAdapter.class, ExaminationAppealPersistenceMapper.class,
    ExaminationPersistenceAdapter.class, ExaminationPersistenceMapper.class, ModuleResultPersistenceAdapter.class,
    StudentPersistenceAdapter.class, StudentTypeMapper.class, StudyPlanPersistenceMapper.class })
class AppealAudienceIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7-alpine");

    @TestConfiguration
    static class Config {
        @Bean Clock clock() { return Clock.systemDefaultZone(); }
        @Bean ConditionalEnrollments conditional() { return mock(ConditionalEnrollments.class); }
        @Bean AccountDirectory accounts() { return mock(AccountDirectory.class); }
    }

    /** Active current careers with the course in their plan; a {@code passed} one also has it in the booklet. */
    private static final String ENROLLED = """
        from people.students s join study.study_plan_courses pc on pc.study_plan_id = s.study_plan_id
        where s.is_current and not s.deleted and s.status = 'ACTIVE' and pc.course_id = :course""";
    private static final String PASSED =
        " and exists (select 1 from academic.examinations e where e.register = s.register and e.course_id = pc.course_id)";

    @Autowired private AppealAudience audience;
    @Autowired private EntityManager em;

    /** Everybody enrolled long ago and no prerequisites, so that every exam is open: the other rules are tested alone. */
    private void everyExamIsOpen() {
        em.createNativeQuery("update people.students set enrolled_on = date '2015-10-01'").executeUpdate();
        em.createNativeQuery("delete from academic.course_prerequisites").executeUpdate();
    }

    @Test
    void whoHasTheCourseInTheirPlanAndHasNotPassedIt() {
        everyExamIsOpen();
        // the plain course that most divides its students between passed and still to pass
        UUID course = (UUID) em.createNativeQuery("""
            select pc.course_id from study.study_plan_courses pc join people.students s on s.study_plan_id = pc.study_plan_id
            left join academic.examinations e on e.register = s.register and e.course_id = pc.course_id
            where s.is_current and not s.deleted and s.status = 'ACTIVE'
              and not exists (select 1 from academic.course_modules m where m.course_id = pc.course_id)
            group by pc.course_id having count(e.register) > 0 and count(*) > count(e.register)
            order by least(count(e.register), count(*) - count(e.register)) desc, pc.course_id limit 1""").getSingleResult();
        List<UUID> enrolled = accounts(ENROLLED, course);
        List<UUID> passed = accounts(ENROLLED + PASSED, course);

        List<UUID> told = audience.whoCanBook(appeal(course, null, LocalDate.now().plusDays(20))).stream().map(UserId::id).toList();

        assertThat(told).isNotEmpty().doesNotContainAnyElementsOf(passed).doesNotHaveDuplicates();
        assertThat(told.size() + passed.size()).isEqualTo(enrolled.size());
        assertThat(enrolled).containsAll(told);
    }

    @Test
    void whoPassedTheModuleThisAcademicYearIsNotToldOfThatModuleButIsOfTheOther() {
        everyExamIsOpen();
        Object[] pending = (Object[]) em.createNativeQuery("""
            select r.course_id, r.module_id, s.account_id, r.academic_year,
                   (select m.id from academic.course_modules m where m.course_id = r.course_id and m.id not in
                       (select r2.module_id from academic.module_results r2 where r2.register = r.register) limit 1)
            from academic.module_results r join people.students s on s.register = r.register
            where r.examination_id is null and s.is_current and s.status = 'ACTIVE'
            order by r.academic_year desc, r.id limit 1""").getSingleResult();
        UUID course = (UUID) pending[0];
        UserId student = new UserId((UUID) pending[2]);
        // a date in the academic year of the result, whatever day the test runs
        LocalDate date = LocalDate.now().plusDays(1);
        int year = date.getMonthValue() >= 9 ? date.getYear() : date.getYear() - 1;
        em.createNativeQuery("update academic.module_results set academic_year = :year where course_id = :course")
            .setParameter("year", year).setParameter("course", course).executeUpdate();

        assertThat(audience.whoCanBook(appeal(course, (UUID) pending[1], date))).doesNotContain(student);
        assertThat(audience.whoCanBook(appeal(course, (UUID) pending[4], date))).contains(student);
    }

    @Test
    void whoEnrolledTooLateForTheLecturesIsNotTold() {
        everyExamIsOpen();
        Object[] row = (Object[]) em.createNativeQuery("""
            select pc.course_id, s.id, s.account_id from study.study_plan_courses pc join people.students s on s.study_plan_id = pc.study_plan_id
            join academic.courses c on c.id = pc.course_id
            where s.is_current and not s.deleted and s.status = 'ACTIVE' and c.year_of_study = 2
              and not exists (select 1 from academic.examinations e where e.register = s.register and e.course_id = c.id)
              and not exists (select 1 from academic.course_modules m where m.course_id = c.id)
            order by s.register, c.name limit 1""").getSingleResult();
        UserId student = new UserId((UUID) row[2]);
        Long appeal = appeal((UUID) row[0], null, LocalDate.now().plusDays(20));
        assertThat(audience.whoCanBook(appeal)).contains(student);

        // enrolled today: a course of the second year is at least a year away
        em.createNativeQuery("update people.students set enrolled_on = current_date where id = :id").setParameter("id", row[1]).executeUpdate();

        assertThat(audience.whoCanBook(appeal)).doesNotContain(student);
    }

    @Test
    void whoHasNotPassedAPrerequisiteIsNotToldUntilTheyDo() {
        everyExamIsOpen();
        Object[] row = (Object[]) em.createNativeQuery("""
            select c.id, p.id, s.register, s.account_id, c.degree_course_id
            from people.students s
            join study.study_plan_courses pc on pc.study_plan_id = s.study_plan_id join academic.courses c on c.id = pc.course_id
            join study.study_plan_courses pp on pp.study_plan_id = s.study_plan_id join academic.courses p on p.id = pp.course_id
            where s.is_current and not s.deleted and s.status = 'ACTIVE' and c.id <> p.id and c.degree_course_id = p.degree_course_id
              and not exists (select 1 from academic.examinations e where e.register = s.register and e.course_id in (c.id, p.id))
              and not exists (select 1 from academic.course_modules m where m.course_id = c.id)
            order by s.register, c.name, p.name limit 1""").getSingleResult();
        UserId student = new UserId((UUID) row[3]);
        Long appeal = appeal((UUID) row[0], null, LocalDate.now().plusDays(20));
        assertThat(audience.whoCanBook(appeal)).contains(student);

        em.createNativeQuery("insert into academic.course_prerequisites values (:degree, :course, :before)")
            .setParameter("degree", row[4]).setParameter("course", row[0]).setParameter("before", row[1]).executeUpdate();
        assertThat(audience.whoCanBook(appeal)).doesNotContain(student);

        // any exam of theirs becomes the prerequisite's: only the pair register, course counts here
        em.createNativeQuery("""
            insert into academic.examinations (id, course_id, course_name_snapshot, examination_date, grade, register,
                student_first_name, student_last_name, with_honors)
            values (gen_random_uuid(), :before, 'before', current_date - 10, 25, :register, 'A', 'B', false)""")
            .setParameter("before", row[1]).setParameter("register", row[2]).executeUpdate();
        assertThat(audience.whoCanBook(appeal)).contains(student);
    }

    @Test
    void nobodyForAnAppealDeletedMeanwhileOrAlreadyHeld() {
        UUID course = (UUID) em.createNativeQuery("select course_id from study.study_plan_courses order by course_id limit 1").getSingleResult();

        assertThat(audience.whoCanBook(-1L)).isEmpty();
        assertThat(audience.whoCanBook(appeal(course, null, LocalDate.now()))).isEmpty();
    }

    @SuppressWarnings("unchecked")
    private List<UUID> accounts(String from, UUID course) {
        return em.createNativeQuery("select s.account_id " + from).setParameter("course", course).getResultList();
    }

    private Long appeal(UUID course, UUID module, LocalDate date) {
        return ((Number) em.createNativeQuery("""
            insert into academic.examination_appeals (course_id, module_id, date, professor_unique_code)
            values (:course, cast(:module as uuid), :date, (select professor_code from people.professors order by professor_code limit 1))
            returning examination_appeal_id""")
            .setParameter("course", course).setParameter("module", module == null ? null : module.toString())
            .setParameter("date", date).getSingleResult()).longValue();
    }
}
